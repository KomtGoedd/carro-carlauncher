package nl.carroautomotive.launcher.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import nl.carroautomotive.launcher.BuildConfig
import nl.carroautomotive.launcher.system.RootShell
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val checkedAt: Long) : UpdateState
    data class Available(val manifest: UpdateManifest, val source: String = "") : UpdateState
    data class Downloading(val manifest: UpdateManifest, val progress: Float) : UpdateState
    data class Installing(val manifest: UpdateManifest) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * Update-server: Carro controleert zelf (bij opstarten en elke 6 uur) of er een nieuwe versie is,
 * downloadt de APK, controleert de SHA-256 en installeert. Met root stil, anders met één
 * bevestiging van Android. Updates moeten met dezelfde sleutel ondertekend zijn (dat dwingt Android af).
 */
class Updater(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    val url: String get() = BuildConfig.UPDATE_URL
    val currentVersion: String get() = BuildConfig.VERSION_NAME

    fun startPeriodicChecks() {
        scope.launch {
            delay(45_000) // eerst de headunit rustig laten opstarten
            while (true) {
                check(silent = true)
                delay(6 * 3_600_000L)
            }
        }
    }

    fun check(silent: Boolean = false) {
        scope.launch { lock.withLock { doCheck(silent) } }
    }

    private val store = context.getSharedPreferences("carro_update", Context.MODE_PRIVATE)

    /** Laatst gevonden pc-server op het (thuis)netwerk. */
    val lanServer: String? get() = store.getString("lan", null)

    private fun doCheck(silent: Boolean) {
        val busy = _state.value
        if (busy is UpdateState.Downloading || busy is UpdateState.Installing) return
        if (!silent) _state.value = UpdateState.Checking
        // 1) de pc op wifi (carro server), 2) internet
        val lan = discoverLan() ?: lanServer
        val sources = listOfNotNull(lan?.let { it to "pc op wifi" }, url to "internet")
        var lastError: Throwable? = null
        for ((u, label) in sources) {
            val m = runCatching {
                UpdateManifest.parse(http(u, maxBytes = 64 * 1024).toString(Charsets.UTF_8), u) ?: error("Ongeldig update-bestand op de server.")
            }.onFailure { lastError = it }.getOrNull() ?: continue
            if (u == lan) store.edit().putString("lan", u).apply()
            _state.value = if (m.isNewerThan(BuildConfig.VERSION_CODE)) UpdateState.Available(m, label) else UpdateState.UpToDate(System.currentTimeMillis())
            return
        }
        _state.value = if (silent && busy !is UpdateState.Checking) busy
        else UpdateState.Failed(friendly(lastError ?: IllegalStateException("Geen update-server gevonden.")))
    }

    /** Luister kort naar de aankondiging van de pc-server (UDP-broadcast op het wifi-netwerk). */
    private fun discoverLan(timeoutMs: Int = 3_500): String? {
        val wifi = context.applicationContext.getSystemService(android.net.wifi.WifiManager::class.java)
        val lock = runCatching { wifi?.createMulticastLock("carro-update")?.apply { setReferenceCounted(false); acquire() } }.getOrNull()
        return try {
            java.net.DatagramSocket(null).use { sock ->
                sock.reuseAddress = true
                sock.broadcast = true
                sock.bind(java.net.InetSocketAddress(LanDiscovery.PORT))
                sock.soTimeout = 500
                val buf = ByteArray(512)
                val end = System.currentTimeMillis() + timeoutMs
                while (System.currentTimeMillis() < end) {
                    val p = java.net.DatagramPacket(buf, buf.size)
                    val ok = runCatching { sock.receive(p) }.isSuccess
                    if (ok) LanDiscovery.parse(String(p.data, 0, p.length, Charsets.UTF_8))?.let { return it }
                }
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { lock?.release() }
        }
    }

    fun install() {
        val m = (_state.value as? UpdateState.Available)?.manifest
            ?: (_state.value as? UpdateState.Failed)?.let { return check() } ?: return
        scope.launch {
            lock.withLock {
                runCatching {
                    val apk = download(m)
                    _state.value = UpdateState.Installing(m)
                    installApk(apk)
                }.onFailure { _state.value = UpdateState.Failed(friendly(it)) }
            }
        }
    }

    private fun download(m: UpdateManifest): File {
        val out = File(context.cacheDir, "update.apk")
        val digest = MessageDigest.getInstance("SHA-256")
        val conn = open(m.apkUrl)
        try {
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: -1L
            var done = 0L
            conn.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n); digest.update(buf, 0, n)
                        done += n
                        if (done > 200L * 1024 * 1024) error("Update-bestand is onverwacht groot.")
                        if (total > 0) _state.value = UpdateState.Downloading(m, done.toFloat() / total)
                    }
                }
            }
        } finally { conn.disconnect() }
        val sha = digest.digest().joinToString("") { "%02x".format(it) }
        if (sha != m.sha256) { out.delete(); error("Download beschadigd (controlegetal klopt niet). Probeer opnieuw.") }
        return out
    }

    private suspend fun installApk(apk: File) {
        // Met root: stil installeren (de launcher herstart vanzelf)
        if (RootShell.isRootAvailable()) {
            val tmp = "/data/local/tmp/carro-update.apk"
            val ok = RootShell.run(listOf("cp '${apk.absolutePath}' $tmp", "chmod 644 $tmp", "pm install -r $tmp", "rm -f $tmp")).ok
            if (ok) return
        }
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            withContext(Dispatchers.Main) {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            error("Sta 'Apps installeren' toe voor Carro en tik daarna nogmaals op Installeren.")
        }
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("carro.apk", 0, apk.length()).use { out -> apk.inputStream().use { it.copyTo(out) }; session.fsync(out) }
            val pi = PendingIntent.getBroadcast(
                context, id, Intent(context, UpdateReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0),
            )
            session.commit(pi.intentSender)
        }
    }

    internal fun installFinished(success: Boolean, message: String?) {
        _state.value = if (success) UpdateState.UpToDate(System.currentTimeMillis())
        else UpdateState.Failed(message?.let { "Installeren mislukt: $it" } ?: "Installeren geannuleerd.")
    }

    private fun open(u: String): HttpURLConnection {
        var target = URL(u)
        repeat(6) {
            if (!UpdateUrls.allowed(target.toString())) error("Onveilig update-adres geweigerd.")
            val c = (target.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000; readTimeout = 30_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "CarroLauncher/${BuildConfig.VERSION_NAME}")
            }
            when (c.responseCode) {
                in 200..299 -> return c
                301, 302, 303, 307, 308 -> { target = URL(target, c.getHeaderField("Location")); c.disconnect() }
                404 -> { c.disconnect(); error("Geen update gevonden op de server (404).") }
                else -> { val code = c.responseCode; c.disconnect(); error("Server gaf fout $code.") }
            }
        }
        error("Te veel doorverwijzingen.")
    }

    private fun http(u: String, maxBytes: Int): ByteArray {
        val c = open(u)
        try {
            c.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > maxBytes) error("Update-bestand te groot.")
                }
                return out.toByteArray()
            }
        } finally { c.disconnect() }
    }

    private fun friendly(e: Throwable) = when (e) {
        is java.net.UnknownHostException, is java.net.ConnectException, is java.net.SocketTimeoutException -> "Geen internet of server onbereikbaar."
        else -> e.message ?: "Onbekende fout."
    }
}
