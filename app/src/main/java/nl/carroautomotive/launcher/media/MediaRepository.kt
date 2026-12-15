package nl.carroautomotive.launcher.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Immutable
data class NowPlaying(
    val packageName: String,
    val title: String,
    val artist: String,
    val art: ImageBitmap?,
    val isPlaying: Boolean,
    val durationMs: Long,
    val positionMs: Long,
    val positionUpdatedAt: Long,
    val speed: Float,
    val album: String = "",
    /** Muziek via Bluetooth van de telefoon (AVRCP), niet van een app op de headunit. */
    val isBluetooth: Boolean = false,
    /** Via CarPlay/Android Auto (ZLink, CPLink, …). */
    val isProjection: Boolean = false,
) {
    /** Actuele positie, doorgerekend sinds de laatste update van de speler. */
    fun livePosition(nowElapsed: Long = SystemClock.elapsedRealtime()): Long {
        if (!isPlaying || positionUpdatedAt <= 0) return positionMs
        val p = positionMs + ((nowElapsed - positionUpdatedAt) * speed).toLong()
        return if (durationMs > 0) p.coerceIn(0, durationMs) else p.coerceAtLeast(0)
    }
}

/**
 * Meldingstoegang: nodig voor mediasessies, en leest de navigatie-melding van Maps/Waze uit
 * (afstand, afslag, aankomsttijd) voor de navigatiekaart op het startscherm.
 */
class CarroMediaListener : NotificationListenerService() {
    override fun onListenerConnected() {
        runCatching { activeNotifications?.forEach { handle(it) } }
    }
    override fun onNotificationPosted(sbn: android.service.notification.StatusBarNotification) = handle(sbn)
    override fun onNotificationRemoved(sbn: android.service.notification.StatusBarNotification) {
        nl.carroautomotive.launcher.nav.NavState.removed(sbn.key)
        if (MediaSource.isProjection(sbn.packageName)) {
            if (ProjectionMeta.current?.pkg == sbn.packageName) ProjectionMeta.update(null)
            nl.carroautomotive.launcher.carplay.ProjectionState.removed()
        }
    }

    /** Alleen echte mediameldingen (MediaStyle / transport), niet 'ZLink actief'. */
    private fun projection(sbn: android.service.notification.StatusBarNotification, n: android.app.Notification) {
        val e = n.extras
        val template = e.getString(android.app.Notification.EXTRA_TEMPLATE).orEmpty()
        val isMedia = template.contains("MediaStyle") || n.category == android.app.Notification.CATEGORY_TRANSPORT ||
            e.containsKey(android.app.Notification.EXTRA_MEDIA_SESSION)
        if (!isMedia) return
        val title = e.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty()
        if (title.isBlank()) return
        val art = runCatching {
            n.getLargeIcon()?.loadDrawable(this)?.let { d ->
                val b = Bitmap.createBitmap(d.intrinsicWidth.coerceIn(64, 512), d.intrinsicHeight.coerceIn(64, 512), Bitmap.Config.ARGB_8888)
                d.setBounds(0, 0, b.width, b.height); d.draw(android.graphics.Canvas(b)); b.asImageBitmap()
            }
        }.getOrNull()
        val playing = n.actions.orEmpty().any { a -> a.title?.toString()?.lowercase()?.let { it.contains("pauze") || it.contains("pause") } == true }
        ProjectionMeta.update(ProjectionMeta.Meta(sbn.packageName, title, e.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString().orEmpty(), art, playing))
    }

    private fun handle(sbn: android.service.notification.StatusBarNotification) {
        val n = sbn.notification ?: return
        if (MediaSource.isProjection(sbn.packageName)) {
            val e = n.extras
            nl.carroautomotive.launcher.carplay.ProjectionState.notification(
                sbn.packageName,
                e.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString(),
                e.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString(),
                e.getString(android.app.Notification.EXTRA_TEMPLATE),
                sbn.isOngoing,
            )
            projection(sbn, n)
        }
        val isNavApp = sbn.packageName in nl.carroautomotive.launcher.nav.NavState.navPackages
        val isNav = n.category == android.app.Notification.CATEGORY_NAVIGATION || (isNavApp && sbn.isOngoing)
        if (!isNav) return
        val e = n.extras
        val info = nl.carroautomotive.launcher.nav.NavInfo.parse(
            sbn.packageName,
            e.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString(),
            (e.getCharSequence(android.app.Notification.EXTRA_TEXT) ?: e.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT))?.toString(),
            e.getCharSequence(android.app.Notification.EXTRA_SUB_TEXT)?.toString(),
            isNavigation = true,
        ) ?: return
        val icon = runCatching {
            n.getLargeIcon()?.loadDrawable(this)?.let { d ->
                val b = Bitmap.createBitmap(d.intrinsicWidth.coerceIn(24, 256), d.intrinsicHeight.coerceIn(24, 256), Bitmap.Config.ARGB_8888)
                d.setBounds(0, 0, b.width, b.height); d.draw(android.graphics.Canvas(b)); b.asImageBitmap()
            }
        }.getOrNull()
        nl.carroautomotive.launcher.nav.NavState.posted(sbn.key, nl.carroautomotive.launcher.nav.NavUi(info, icon))
    }
}

/** Volgt de actieve mediasessie (Spotify, YouTube Music, fabrieks-speler, BT-audio…). */
class MediaRepository(private val context: Context) {

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    private val store = context.getSharedPreferences("carro_media", Context.MODE_PRIVATE)
    private val covers = android.util.LruCache<String, ImageBitmap>(40)
    private val noCover = HashSet<String>()
    private val fetching = HashSet<String>()
    @Volatile private var currentKey: String? = null
    private var lastResumeAttempt = 0L
    private var lastKick = 0L

    private val msm = context.getSystemService(MediaSessionManager::class.java)
    private val listenerComponent = ComponentName(context, CarroMediaListener::class.java)
    private val main = Handler(Looper.getMainLooper())

    private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying.asStateFlow()

    private val _hasAccess = MutableStateFlow(hasAccess())
    val access: StateFlow<Boolean> = _hasAccess.asStateFlow()

    private var controller: MediaController? = null

    /** Speelt er nu Bluetooth-muziek volgens de mediasessie (ook als de telefoon geen titel meestuurt)? */
    private val _btSessionPlaying = MutableStateFlow(false)
    val btSessionPlaying: StateFlow<Boolean> = _btSessionPlaying.asStateFlow()
    private var started = false

    init {
        ProjectionMeta.onChange = { main.post { publish() } }
        // Phone Link verbonden maar zonder titels: elke 2 s kijken of er geluid speelt ("CarPlay speelt")
        scope.launch {
            while (true) {
                kotlinx.coroutines.delay(2_000)
                if (nl.carroautomotive.launcher.carplay.ProjectionState.hint.value?.connected == true) main.post { publish() }
            }
        }
    }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publish()
            if (state?.state != PlaybackState.STATE_PLAYING) refreshSessions()
        }
        override fun onSessionDestroyed() = refreshSessions()
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        choose(list.orEmpty())
    }

    fun hasAccess(): Boolean = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /** Opnieuw aanroepen na terugkeer uit de instellingen (onResume). */
    fun start() {
        if (!hasAccess()) grantSelf()
        _hasAccess.value = hasAccess()
        if (!_hasAccess.value || msm == null) return
        try {
            if (!started) {
                msm.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent, main)
                started = true
            }
            refreshSessions()
        } catch (_: SecurityException) {
            _hasAccess.value = false
        }
    }

    /**
     * Carro heeft op de meeste units WRITE_SECURE_SETTINGS (via adb of root gegeven): dan zetten we de
     * meldingstoegang zelf aan, zodat de muziekkaart meteen werkt zonder door de instellingen te hoeven.
     */
    private fun grantSelf() {
        if (context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        runCatching {
            val cr = context.contentResolver
            val cur = android.provider.Settings.Secure.getString(cr, ListenerSetting.KEY)
            android.provider.Settings.Secure.putString(cr, ListenerSetting.KEY, ListenerSetting.withComponent(cur, listenerComponent.flattenToString()))
        }.onFailure { android.util.Log.w("CarroMedia", "meldingstoegang zelf geven mislukt", it) }
    }

    private fun refreshSessions() {
        try {
            choose(msm?.getActiveSessions(listenerComponent).orEmpty())
        } catch (_: SecurityException) {
            _hasAccess.value = false
        }
    }

    private fun choose(list: List<MediaController>) {
        list.firstOrNull { MediaSource.isProjection(it.packageName) }?.let {
            nl.carroautomotive.launcher.carplay.ProjectionState.pkg = it.packageName
            nl.carroautomotive.launcher.carplay.ProjectionState.sessionSeen(true)
        }
        val best = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        if (best?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(callback)
            controller = best
            best?.registerCallback(callback, main)
        }
        publish()
    }

    private var lastArtKey: Any? = null
    private var lastArt: ImageBitmap? = null

    private fun publish() {
        val c = controller
        val md = c?.metadata
        val btPlaying = c != null && MediaSource.isBluetooth(c.packageName) && c.playbackState?.state == PlaybackState.STATE_PLAYING
        val now = SystemClock.elapsedRealtime()
        if (c != null && BtFocusKick.shouldKick(_btSessionPlaying.value, btPlaying, lastKick, now)) {
            // Telefoon begon zelf te spelen: zonder 'play' vanaf de unit krijgt de A2DP-sink geen
            // audiofocus en hoor je niets. Eén 'play' is onschuldig (hij speelt al) en zet het geluid aan.
            lastKick = now
            val t = c.transportControls
            main.postDelayed({ runCatching { t.play() } }, 400)
        }
        _btSessionPlaying.value = btPlaying
        if (c == null || md == null || (md.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank() && ProjectionMeta.current != null)) {
            // Geen bruikbare sessie: dan eventueel wat er via CarPlay/Android Auto speelt (uit de mediamelding)
            _nowPlaying.value = ProjectionMeta.current?.let { m ->
                val (artist, title) = TrackText.split(m.title, m.artist)
                NowPlaying(m.pkg, title, artist, m.art, m.playing, 0, 0, 0, 1f, isProjection = true)
            } ?: linkedFallback()
            return
        }
        val st = c.playbackState
        val bmp: Bitmap? = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (bmp !== lastArtKey) {
            lastArtKey = bmp
            lastArt = bmp?.let { runCatching { it.asImageBitmap() }.getOrNull() }
        }
        val (artist, title) = TrackText.split(
            md.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).orEmpty(),
            md.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE).orEmpty(),
        )
        val playing = st?.state == PlaybackState.STATE_PLAYING
        if (playing && userPaused) setUserPaused(false)
        val key = "$artist|$title"
        currentKey = key
        // Geen hoes meegestuurd (vaak bij Bluetooth): via de art-URI of online opzoeken
        val art = lastArt ?: covers.get(key) ?: run {
            fetchCover(key, artist, title, listOf(
                MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
            ).mapNotNull { md.getString(it)?.takeIf { u -> u.isNotBlank() } })
            null
        }
        _nowPlaying.value = NowPlaying(
            packageName = c.packageName,
            title = title,
            artist = artist,
            art = art,
            album = md.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
            isBluetooth = MediaSource.isBluetooth(c.packageName),
            isProjection = MediaSource.isProjection(c.packageName),
            isPlaying = playing,
            durationMs = md.getLong(MediaMetadata.METADATA_KEY_DURATION),
            positionMs = st?.position ?: 0L,
            positionUpdatedAt = st?.lastPositionUpdateTime ?: 0L,
            speed = st?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
        )
    }

    /**
     * CarPlay/Android Auto verbonden, maar ZLink geeft geen titels door: toon in elk geval dát er muziek
     * via de telefoon speelt, met werkende knoppen (mediatoetsen die ZLink doorgeeft aan de telefoon).
     */
    private fun linkedFallback(): NowPlaying? {
        val ps = nl.carroautomotive.launcher.carplay.ProjectionState
        val hint = ps.hint.value ?: return null
        if (!hint.connected) return null
        val playing = runCatching { context.getSystemService(android.media.AudioManager::class.java).isMusicActive }.getOrDefault(false)
        val via = when (hint.phone) {
            nl.carroautomotive.launcher.carplay.PhoneProjection.Phone.IPHONE -> "CarPlay"
            nl.carroautomotive.launcher.carplay.PhoneProjection.Phone.ANDROID -> "Android Auto"
            null -> "Phone Link"
        }
        return NowPlaying(
            ps.pkg ?: "com.zjinnova.zlink", if (playing) "Muziek via $via" else "$via verbonden",
            if (playing) "Speelt vanaf je telefoon" else "Start muziek op je telefoon of tik op afspelen",
            null, playing, 0, 0, 0, 1f, isProjection = true,
        )
    }

    fun playPause() {
        val t = controller?.transportControls ?: return mediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY)
        if (_nowPlaying.value?.isPlaying == true) { setUserPaused(true); t.pause() } else { setUserPaused(false); t.play() }
    }

    // ------------------------------------------------------------------ hoezen

    private fun fetchCover(key: String, artist: String, title: String, uris: List<String>) {
        if (title.isBlank() || key in noCover || !fetching.add(key)) return
        scope.launch {
            val img = uris.firstNotNullOfOrNull { loadUri(it) } ?: online(artist, title)
            main.post {
                fetching.remove(key)
                if (img != null) { covers.put(key, img); if (currentKey == key) publish() } else noCover.add(key)
            }
        }
    }

    private fun loadUri(u: String): ImageBitmap? = runCatching {
        val uri = android.net.Uri.parse(u)
        if (uri.scheme == "https") return httpImage(u)
        context.contentResolver.openInputStream(uri)?.use { decode(it.readBytes()) }
    }.getOrNull()

    private fun online(artist: String, title: String): ImageBitmap? = runCatching {
        val search = CoverSearch.url(artist, title) ?: return null
        val json = http(search, 256 * 1024)?.toString(Charsets.UTF_8) ?: return null
        CoverSearch.parse(json)?.let { httpImage(it) }
    }.getOrNull()

    private fun httpImage(u: String) = http(u, 4 * 1024 * 1024)?.let { decode(it) }

    private fun decode(bytes: ByteArray): ImageBitmap? {
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        var sample = 1
        while (o.outWidth / (sample * 2) >= 600) sample *= 2
        return android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }

    private fun http(u: String, max: Int): ByteArray? {
        val c = (java.net.URL(u).openConnection() as java.net.HttpURLConnection).apply {
            connectTimeout = 8000; readTimeout = 10000; setRequestProperty("User-Agent", "CarroLauncher")
        }
        return try {
            if (c.responseCode !in 200..299) null
            else c.inputStream.use { i -> i.readBytes().takeIf { it.size <= max } }
        } finally { c.disconnect() }
    }

    // ------------------------------------------------------------------ automatisch hervatten

    private val userPaused get() = store.getBoolean("user_paused", false)
    private fun setUserPaused(v: Boolean) = store.edit().putBoolean("user_paused", v).apply()

    /**
     * Na opstarten, terugkomen uit standby of verbinden van de telefoon: speel vanzelf verder.
     * Eerst via de mediasessie, anders met een 'play'-mediatoets (die gaat naar de laatste speler, ook Bluetooth).
     */
    fun resumeIfWanted(enabled: Boolean) {
        scope.launch {
            kotlinx.coroutines.delay(5_000) // Bluetooth en spelers de tijd geven om te verbinden
            repeat(2) { attempt ->
                val now = System.currentTimeMillis()
                val playing = _nowPlaying.value?.isPlaying == true
                if (attempt == 0 && !AutoResume.shouldResume(enabled, userPaused, playing, lastResumeAttempt, now)) return@launch
                if (attempt == 1 && (playing || !enabled)) return@launch
                lastResumeAttempt = now
                main.post { refreshSessions() }
                kotlinx.coroutines.delay(300)
                val t = controller?.transportControls
                if (t != null) t.play() else mediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY)
                kotlinx.coroutines.delay(7_000)
            }
        }
    }

    private fun mediaKey(code: Int) {
        val am = context.getSystemService(android.media.AudioManager::class.java) ?: return
        am.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, code))
    }

    fun next() { controller?.transportControls?.skipToNext() ?: mediaKey(android.view.KeyEvent.KEYCODE_MEDIA_NEXT) }
    fun previous() { controller?.transportControls?.skipToPrevious() ?: mediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
    fun seekTo(ms: Long) = controller?.transportControls?.seekTo(ms)
}
