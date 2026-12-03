package nl.carroautomotive.launcher.dev

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.session.MediaSessionManager
import android.os.Build
import android.telecom.TelecomManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import nl.carroautomotive.launcher.CarroApp
import nl.carroautomotive.launcher.media.CarroMediaListener
import kotlin.coroutines.resume

/** Haalt persoonsgegevens uit een rapport voordat het de headunit verlaat. */
object Redact {
    private val mac = Regex("(?i)\\b[0-9a-f]{2}(:[0-9a-f]{2}){5}\\b")
    private val phone = Regex("(?<![\\w.:])(\\+|00|0)\\d[\\d \\-]{7,}\\d")
    fun text(s: String) = s.replace(mac, "XX:XX:XX:XX:XX:XX").replace(phone, "[nummer]")
}

/** Verdeelt het rapport over schermpagina's die goed leesbaar zijn op een foto. */
object Pages {
    fun split(text: String, linesPerPage: Int, maxChars: Int): List<List<String>> =
        text.lines().flatMap { l -> if (l.isEmpty()) listOf("") else l.chunked(maxChars) }.chunked(linesPerPage)
}

/**
 * Technisch rapport voor support (bellen, Bluetooth, media, navigatie), zonder contacten,
 * nummers of apparaatnamen. Wordt op het scherm getoond om te fotograferen (geen internet nodig).
 */
class Diagnose(private val app: CarroApp) {

    private val pm = app.packageManager

    suspend fun collect(): String = Redact.text(buildString {
        line("CARRO DIAGNOSE ${nl.carroautomotive.launcher.BuildConfig.VERSION_NAME}")
        section("TOESTEL")
        line("model=${Build.MANUFACTURER} ${Build.MODEL} board=${Build.BOARD} hw=${Build.HARDWARE} sdk=${Build.VERSION.SDK_INT} release=${Build.VERSION.RELEASE}")
        line("display=${Build.DISPLAY} type=${Build.TYPE} tags=${Build.TAGS}")
        val dm = app.resources.displayMetrics
        line("scherm=${dm.widthPixels}x${dm.heightPixels} dpi=${dm.densityDpi}")
        for (p in listOf("ro.board.platform", "ro.product.board", "ro.hardware", "ro.build.display.id", "ro.vendor.product.model", "persist.sys.bt.type", "ro.bt.type", "ro.atc.carplay.wireless")) {
            line("$p=${prop(p)}")
        }

        section("CARRO")
        line("standaard-startscherm=${app.system.home.isDefaultHome()}")
        val telecom = app.getSystemService(TelecomManager::class.java)
        line("standaard-telefoonapp=${runCatching { telecom?.defaultDialerPackage }.getOrNull()}")
        listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG, Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE,
            "android.permission.BLUETOOTH_CONNECT", Manifest.permission.WRITE_SECURE_SETTINGS, Manifest.permission.READ_LOGS).forEach {
            line("perm ${it.substringAfterLast('.')}=${app.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED}")
        }
        line("keuzes=${app.prefs.state.value.roleApps} dock=${app.prefs.state.value.dock}")

        section("TELECOM")
        runCatching {
            @SuppressLint("MissingPermission")
            val accounts = telecom?.callCapablePhoneAccounts.orEmpty()
            line("belaccounts=${accounts.size}")
            accounts.forEach { h -> line("  account ${h.componentName.flattenToShortString()} id=${h.id.take(4)}…") }
        }.onFailure { line("belaccounts: ${it.javaClass.simpleName} ${it.message}") }
        val status = app.phone.computeStatus()
        line("route=${status.route} bt-accounts=${status.btPhoneAccounts} vendor=${status.vendor}")
        line("hfp: ${app.phone.hfp.probe()}")
        runCatching {
            val cr = app.contentResolver
            val types = HashMap<String, Int>()
            cr.query(android.provider.ContactsContract.RawContacts.CONTENT_URI, arrayOf(android.provider.ContactsContract.RawContacts.ACCOUNT_TYPE), null, null, null)?.use { c ->
                while (c.moveToNext()) { val t = c.getString(0) ?: "lokaal"; types[t] = (types[t] ?: 0) + 1 }
            }
            line("contacten per account=$types")
            val calls = cr.query(android.provider.CallLog.Calls.CONTENT_URI, arrayOf(android.provider.CallLog.Calls._ID), null, null, null)?.use { it.count }
            line("oproeplijst=$calls")
        }.onFailure { line("contacten: ${it.message}") }
        handlers("DIAL", Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:1")))
        handlers("CALL", Intent(Intent.ACTION_CALL, android.net.Uri.parse("tel:1")))
        services("InCallService", Intent("android.telecom.InCallService"))
        services("ConnectionService", Intent("android.telecom.ConnectionService"))

        section("BLUETOOTH")
        bluetooth(this)

        section("MEDIA")
        runCatching {
            val msm = app.getSystemService(MediaSessionManager::class.java)
            msm?.getActiveSessions(android.content.ComponentName(app, CarroMediaListener::class.java))?.forEach { c ->
                line("sessie ${c.packageName} state=${c.playbackState?.state} meta=${c.metadata?.keySet()?.sorted()}")
            }
        }.onFailure { line("sessies: ${it.message}") }
        line("phone-link=${nl.carroautomotive.launcher.carplay.ProjectionState.hint.value} pkg=${nl.carroautomotive.launcher.carplay.ProjectionState.pkg}")
        synchronized(nl.carroautomotive.launcher.carplay.ProjectionState.recent) {
            nl.carroautomotive.launcher.carplay.ProjectionState.recent.forEach { line("  melding $it") }
        }
        line("nu-speelt=${app.media.nowPlaying.value?.let { "pkg=${it.packageName} bt=${it.isBluetooth} hoes=${it.art != null} speelt=${it.isPlaying}" }}")
        line("navigatie=${nl.carroautomotive.launcher.nav.NavState.nav.value?.info}")

        section("FABRIEKS-APPS")
        val pkgs = pm.getInstalledPackages(0).map { it.packageName }.sorted()
        val interesting = pkgs.filter { p -> listOf("com.ts.", "com.syu", "bt", "bluetooth", "dial", "phone", "telecom", "zlink", "carplay", "autolink", "hzbhd", "junsun", "hcn").any { p.lowercase().contains(it) } }
        line("pakketten (${pkgs.size}): ${interesting.joinToString()}")
        interesting.filter { it.startsWith("com.ts") || it.contains("bluetooth") || it.endsWith(".bt") || it.contains("syu.bt") || it.startsWith("com.hcn.autosetting") }.take(7).forEach { components(this, it) }

        section("LOG")
        val log = runCatching {
            ProcessBuilder("logcat", "-d", "-t", "2500").redirectErrorStream(true).start().inputStream.bufferedReader().readLines()
        }.getOrDefault(emptyList())
        val keys = listOf("Hfp", "HeadsetClient", "Telecom", "InCall", "Pbap", "Avrcp", "A2dpSink", "Bluetooth", "Carro", "com.ts.bt", "BtService", "AndroidRuntime")
        log.filter { l -> keys.any { l.contains(it, ignoreCase = true) } }.takeLast(90).forEach { line(it) }
        if (log.size < 50) line("(alleen Carro-log: geen leesrechten op het systeemlog)")
    })

    private fun StringBuilder.line(s: String) { appendLine(s) }
    private fun StringBuilder.section(s: String) { appendLine(); appendLine("== $s ==") }

    private fun prop(name: String): String = runCatching {
        ProcessBuilder("getprop", name).start().inputStream.bufferedReader().readText().trim()
    }.getOrDefault("?")

    private fun StringBuilder.handlers(label: String, i: Intent) {
        val list = pm.queryIntentActivities(i, PackageManager.MATCH_ALL).map { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
        line("$label → ${list.ifEmpty { listOf("(geen)") }.joinToString()}")
    }

    private fun StringBuilder.services(label: String, i: Intent) {
        val list = pm.queryIntentServices(i, PackageManager.MATCH_ALL).map { "${it.serviceInfo.packageName}/${it.serviceInfo.name}" }
        line("$label → ${list.ifEmpty { listOf("(geen)") }.joinToString()}")
    }

    @Suppress("DEPRECATION")
    private fun StringBuilder.components(sb: StringBuilder, pkg: String) {
        runCatching {
            val info = pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS)
            line("[$pkg] versie=${info.versionName} system=${(info.applicationInfo?.flags ?: 0) and android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0} uid=${info.applicationInfo?.uid}")
            info.activities.orEmpty().filter { it.exported }.forEach { line("  A ${it.name}") }
            info.services.orEmpty().filter { it.exported }.forEach { line("  S ${it.name} perm=${it.permission}") }
            info.receivers.orEmpty().filter { it.exported }.take(40).forEach { line("  R ${it.name}") }
            info.providers.orEmpty().filter { it.exported }.forEach { line("  P ${it.name} auth=${it.authority}") }
        }.onFailure { line("[$pkg] ${it.message}") }
    }

    @SuppressLint("MissingPermission")
    private suspend fun bluetooth(sb: StringBuilder) = with(sb) {
        val a: BluetoothAdapter = app.getSystemService(BluetoothManager::class.java)?.adapter ?: return line("geen bluetooth-adapter")
        runCatching {
            line("aan=${a.isEnabled} gekoppeld=${a.bondedDevices?.size}")
            // 1 HEADSET, 2 A2DP, 11 A2DP_SINK, 12 AVRCP_CONTROLLER, 16 HEADSET_CLIENT, 17 PBAP_CLIENT, 18 MAP_CLIENT
            val names = mapOf(1 to "HEADSET", 2 to "A2DP", 11 to "A2DP_SINK", 12 to "AVRCP_CONTROLLER", 16 to "HEADSET_CLIENT (bellen)", 17 to "PBAP_CLIENT (contacten)", 18 to "MAP_CLIENT")
            for ((id, n) in names) {
                val state = runCatching { a.getProfileConnectionState(id) }.getOrDefault(-1)
                val proxy = withTimeoutOrNull(2500) {
                    suspendCancellableCoroutine { cont ->
                        val ok = runCatching {
                            a.getProfileProxy(app, object : BluetoothProfile.ServiceListener {
                                override fun onServiceConnected(p: Int, proxy: BluetoothProfile) {
                                    val connected = runCatching { proxy.connectedDevices.size }.getOrDefault(-1)
                                    runCatching { a.closeProfileProxy(p, proxy) }
                                    if (cont.isActive) cont.resume("ja (verbonden apparaten=$connected)")
                                }
                                override fun onServiceDisconnected(p: Int) = Unit
                            }, id)
                        }.getOrDefault(false)
                        if (!ok && cont.isActive) cont.resume("nee")
                    }
                } ?: "geen antwoord"
                line("profiel $n: state=$state proxy=$proxy")
            }
        }.onFailure { line("bluetooth: ${it.javaClass.simpleName} ${it.message}") }
        delay(10)
    }
}
