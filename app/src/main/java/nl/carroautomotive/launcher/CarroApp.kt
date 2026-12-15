package nl.carroautomotive.launcher

import android.app.Application
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import nl.carroautomotive.launcher.apps.AppRepository
import nl.carroautomotive.launcher.carplay.CarPlayRepository
import nl.carroautomotive.launcher.core.Prefs
import nl.carroautomotive.launcher.drive.DriveRepository
import nl.carroautomotive.launcher.media.MediaRepository
import nl.carroautomotive.launcher.phone.CallManager
import nl.carroautomotive.launcher.sound.SoundFx
import nl.carroautomotive.launcher.status.StatusRepository
import nl.carroautomotive.launcher.system.Privileged
import nl.carroautomotive.launcher.system.SystemActions

/** Eenvoudige handmatige DI: één instantie per proces, leeft zolang de launcher leeft. */
class CarroApp : Application() {
    lateinit var prefs: Prefs; private set
    lateinit var sound: SoundFx; private set
    lateinit var apps: AppRepository; private set
    lateinit var media: MediaRepository; private set
    lateinit var drive: DriveRepository; private set
    lateinit var status: StatusRepository; private set
    lateinit var system: SystemActions; private set
    lateinit var carPlay: CarPlayRepository; private set
    lateinit var privileged: Privileged; private set
    lateinit var phone: nl.carroautomotive.launcher.phone.PhoneRepository; private set
    lateinit var updater: nl.carroautomotive.launcher.update.Updater; private set
    lateinit var phoneLink: nl.carroautomotive.launcher.carplay.PhoneLinkController; private set
    lateinit var bt: nl.carroautomotive.launcher.bluetooth.BtManager; private set
    lateinit var quick: nl.carroautomotive.launcher.system.QuickSettings; private set
    lateinit var callOverlay: nl.carroautomotive.launcher.phone.CallOverlay; private set

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        sound = SoundFx(this)
        apps = AppRepository(this)
        media = MediaRepository(this)
        drive = DriveRepository(this)
        status = StatusRepository(this)
        system = SystemActions(this, prefs)
        carPlay = CarPlayRepository(this)
        privileged = Privileged(this)
        phone = nl.carroautomotive.launcher.phone.PhoneRepository(this)
        updater = nl.carroautomotive.launcher.update.Updater(this).also { it.startPeriodicChecks() }
        phoneLink = nl.carroautomotive.launcher.carplay.PhoneLinkController(this)
        bt = nl.carroautomotive.launcher.bluetooth.BtManager(this).also { it.start() }
        quick = nl.carroautomotive.launcher.system.QuickSettings(this).also { it.ensureWifiOn() }
        callOverlay = nl.carroautomotive.launcher.phone.CallOverlay(this, sound)
        // Zodra de unit met wifi verbindt (bijv. thuis op de oprit): kijken of de pc een update klaar heeft
        var lastWifiCheck = 0L
        androidx.core.content.ContextCompat.registerReceiver(this, object : android.content.BroadcastReceiver() {
            override fun onReceive(c: android.content.Context, i: android.content.Intent) {
                @Suppress("DEPRECATION")
                val info = i.getParcelableExtra<android.net.NetworkInfo>(android.net.wifi.WifiManager.EXTRA_NETWORK_INFO)
                val now = System.currentTimeMillis()
                if (info?.isConnected == true && now - lastWifiCheck > 10 * 60_000L) {
                    lastWifiCheck = now
                    main.postDelayed({ updater.check(silent = true) }, 15_000)
                }
            }
        }, android.content.IntentFilter(android.net.wifi.WifiManager.NETWORK_STATE_CHANGED_ACTION), androidx.core.content.ContextCompat.RECEIVER_EXPORTED)
        // Belscherm-venster weghalen zodra er geen gesprek meer is
        kotlinx.coroutines.MainScope().launch {
            CallManager.calls.collect { calls -> if (calls.isEmpty()) { kotlinx.coroutines.delay(700); if (CallManager.calls.value.isEmpty()) callOverlay.hide() } }
        }

        // Belgeluiden: 'verbonden' bij opnemen, 'opgehangen' als het gesprek eindigt
        kotlinx.coroutines.MainScope().launch {
            var before = emptyMap<Int, nl.carroautomotive.launcher.phone.CallUi.State>()
            CallManager.calls.collect { calls ->
                val after = calls.associate { it.id to it.state }
                when (nl.carroautomotive.launcher.phone.CallTones.next(before, after)) {
                    nl.carroautomotive.launcher.phone.CallTones.Tone.CONNECTED -> sound.playCall(SoundFx.Kind.CALL_CONNECTED)
                    nl.carroautomotive.launcher.phone.CallTones.Tone.ENDED -> sound.playCall(SoundFx.Kind.CALL_ENDED)
                    null -> Unit
                }
                before = after
            }
        }
        // Carro-beltoon als systeembeltoon (de Bluetooth-stack speelt die zelf af bij een inkomend gesprek)
        val ringtone = nl.carroautomotive.launcher.sound.CarroRingtone(this, prefs)
        kotlinx.coroutines.MainScope().launch {
            prefs.state.map { it.carroRingtone to it.callSounds }.distinctUntilChanged().collect { (ring, fx) ->
                sound.callSounds = fx
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ringtone.apply(ring) }
            }
        }

        // Bellen via de Bluetooth-belfunctie (HFP) van de headunit: Carro-belscherm bij elk gesprek
        phone.hfp.connect { CallManager.hfpResync(); phone.refresh() }
        nl.carroautomotive.launcher.phone.HfpClient.register(
            this,
            onCall = { native ->
                if (CallManager.hfpCallChanged(native)) showCallScreen()
            },
            onConnection = { CallManager.hfpResync(); phone.refresh() },
        )

        // Weergave: zoom en kleurthema direct toepassen (en bij elke wijziging)
        val dm = resources.displayMetrics
        kotlinx.coroutines.MainScope().launch {
            prefs.state.collect { s ->
                nl.carroautomotive.launcher.ui.theme.UiPrefs.zoom =
                    if (s.zoom > 0f) nl.carroautomotive.launcher.ui.theme.Zoom.clamp(s.zoom)
                    else nl.carroautomotive.launcher.ui.theme.Zoom.auto(maxOf(dm.widthPixels, dm.heightPixels), minOf(dm.widthPixels, dm.heightPixels))
                nl.carroautomotive.launcher.ui.theme.UiPrefs.palette = nl.carroautomotive.launcher.ui.theme.Palettes.byId(s.themeId)
                nl.carroautomotive.launcher.ui.theme.UiPrefs.light = s.light
                nl.carroautomotive.launcher.ui.theme.UiPrefs.perf = s.perf?.let { nl.carroautomotive.launcher.ui.theme.Perf.byId(it) }
                    ?: run {
                        val am = getSystemService(android.app.ActivityManager::class.java)
                        val mi = android.app.ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
                        nl.carroautomotive.launcher.ui.theme.Perf.auto(mi.totalMem / (1024 * 1024), Runtime.getRuntime().availableProcessors())
                    }
            }
        }

        // Bluetooth-muziek hoorbaar houden (Junsun opent de audio-uitgang alleen bij geluid van de unit zelf)
        val keepAlive = nl.carroautomotive.launcher.media.BtAudioKeepAlive()
        val a2dpPlaying = kotlinx.coroutines.flow.MutableStateFlow(false)
        val a2dp = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: android.content.Context, i: android.content.Intent) {
                val st = i.getIntExtra(nl.carroautomotive.launcher.media.BtAudioKeepAlive.EXTRA_STATE, -1)
                a2dpPlaying.value = i.action == nl.carroautomotive.launcher.media.BtAudioKeepAlive.ACTION_A2DP_SINK_PLAYING &&
                    st == nl.carroautomotive.launcher.media.BtAudioKeepAlive.STATE_PLAYING
            }
        }
        androidx.core.content.ContextCompat.registerReceiver(
            this, a2dp,
            android.content.IntentFilter().apply {
                addAction(nl.carroautomotive.launcher.media.BtAudioKeepAlive.ACTION_A2DP_SINK_PLAYING)
                addAction(nl.carroautomotive.launcher.media.BtAudioKeepAlive.ACTION_A2DP_SINK_CONNECTION)
            },
            androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
        )
        kotlinx.coroutines.MainScope().launch {
            kotlinx.coroutines.flow.combine(prefs.state, a2dpPlaying, media.btSessionPlaying) { s, a, b ->
                nl.carroautomotive.launcher.media.BtAudioKeepAlive.wanted(s.btAudioKeepAlive, a, b)
            }.collect { keepAlive.set(it) }
        }

        // Muziek vanzelf verder: bij opstarten, terugkomen uit standby (scherm aan) en als de telefoon verbindt
        media.resumeIfWanted(prefs.state.value.autoResume)
        val wake = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: android.content.Context, i: android.content.Intent) = media.resumeIfWanted(prefs.state.value.autoResume)
        }
        val filter = android.content.IntentFilter().apply {
            addAction(android.content.Intent.ACTION_SCREEN_ON)
            addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED)
        }
        androidx.core.content.ContextCompat.registerReceiver(this, wake, filter, androidx.core.content.ContextCompat.RECEIVER_EXPORTED)
    }

    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    /** Jancar/Podofo-unit? Dan neemt Carro het belscherm vanzelf over (zie CallScreenPolicy). */
    private val jancar: Boolean by lazy {
        val p = nl.carroautomotive.launcher.phone.CallScreenPolicy.JANCAR_BT_SERVICE
        nl.carroautomotive.launcher.phone.CallScreenPolicy.isJancar(
            listOfNotNull(runCatching { packageManager.getPackageInfo(p, 0).packageName }.getOrNull()),
        )
    }

    /**
     * Carro-belscherm tonen. De fabrieksapp opent kort daarna een eigen 'Call Active'-venster;
     * daarom halen we het Carro-scherm een paar keer opnieuw naar voren (alleen zolang er een gesprek is).
     */
    private fun showCallScreen() {
        // Geen Telecom (bijv. Jancar/vendor-firmware): de fabrieks-belbalk (TYPE_SYSTEM_ERROR) ligt
        // hoe dan ook bovenop en handelt het gesprek af. Carro's overlay forceren geeft alleen CPU-last
        // en crashes, dus die tonen we dan niet.
        if (!nl.carroautomotive.launcher.phone.CallScreenPolicy.show(CallManager.telecomBound, prefs.state.value.podofoMode, jancar)) return
        // Carro is de echte belafhandelaar → belscherm als venster boven alles.
        if (nl.carroautomotive.launcher.phone.CallScreenPolicy.useOverlay(jancar, callOverlay.allowed())) {
            main.postDelayed({ if (CallManager.calls.value.isNotEmpty() && !callOverlay.showing) callOverlay.show() }, 0)
            return
        }
        listOf(0L, 600L, 1500L, 3000L).forEach { d ->
            main.postDelayed({
                if (CallManager.calls.value.isNotEmpty()) runCatching {
                    startActivity(
                        android.content.Intent(this, nl.carroautomotive.launcher.phone.PhoneActivity::class.java)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                            .putExtra(nl.carroautomotive.launcher.phone.PhoneActivity.EXTRA_IN_CALL, true),
                    )
                }
            }, d)
        }
    }
}
