package nl.carroautomotive.launcher.dev

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.carroautomotive.launcher.BuildConfig
import nl.carroautomotive.launcher.CarroApp
import nl.carroautomotive.launcher.system.Privileged
import nl.carroautomotive.launcher.system.Privileged.Table
import nl.carroautomotive.launcher.system.RootShell
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class DevToggles(
    val usbDebugging: Boolean = false,
    val wifiAdb: Boolean = false,
    val stayAwake: Boolean = false,
    val showTouches: Boolean = false,
    val pointerLocation: Boolean = false,
    val animationScale: Float = 1f,
)

@Immutable
/** Alles wat root nodig heeft (verplaatst uit Instellingen). */
data class RootState(
    val root: Boolean? = null,
    val launchers: List<String> = emptyList(),
    val kept: List<String> = emptyList(),
    val disabled: List<String> = emptyList(),
    val bootAnimInstalled: Boolean = false,
    /** Fabrieks-belscherm (com.autochips.bluetooth) uitgeschakeld? null = niet aanwezig. */
    val vendorCallUiDisabled: Boolean? = null,
)

data class DevCapabilities(val secureSettings: Boolean = false, val root: Boolean? = null, val readLogs: Boolean = false)

class DevViewModel(app: Application) : AndroidViewModel(app) {

    private val g = app as CarroApp
    val privileged = g.privileged
    val pin = PinGuard(PrefsStore(app), BuildConfig.DEFAULT_DEV_PIN)
    private val troubleshooter = Troubleshooter(standardChecks(g, privileged))

    private val _results = MutableStateFlow<List<CheckResult>>(emptyList())
    val results: StateFlow<List<CheckResult>> = _results.asStateFlow()

    private val _running = MutableStateFlow<String?>(null)
    val running: StateFlow<String?> = _running.asStateFlow()

    private val _toggles = MutableStateFlow(DevToggles())
    val toggles: StateFlow<DevToggles> = _toggles.asStateFlow()

    private val _root = MutableStateFlow(RootState())
    val rootState: StateFlow<RootState> = _root.asStateFlow()

    fun refreshRoot(checkSu: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val sys = g.system
            val plan = runCatching { sys.previewTakeover() }.getOrNull()
            val s = g.prefs.state.value
            val vendor = runCatching { getApplication<Application>().packageManager.getApplicationInfo(VENDOR_CALL_UI, 0).enabled.not() }.getOrNull()
            _root.value = RootState(
                root = if (checkSu || _root.value.root == null) nl.carroautomotive.launcher.system.RootShell.isRootAvailable(refresh = checkSu) else _root.value.root,
                launchers = plan?.let { p -> (p.toDisable + p.kept.map { it.packageName }).map(sys.home::label) }.orEmpty(),
                kept = plan?.kept?.map { sys.home.label(it.packageName) }.orEmpty(),
                disabled = s.disabledLaunchers.map(sys.home::label),
                bootAnimInstalled = s.bootAnimMethod != null,
                vendorCallUiDisabled = vendor,
            )
        }
    }

    private fun rootAction(label: String, block: suspend () -> nl.carroautomotive.launcher.system.SystemActions.Outcome) = busy(label) {
        when (val o = block()) {
            is nl.carroautomotive.launcher.system.SystemActions.Outcome.Done -> toast(o.message)
            is nl.carroautomotive.launcher.system.SystemActions.Outcome.Partial -> toast(o.message)
            is nl.carroautomotive.launcher.system.SystemActions.Outcome.Failed -> toast(o.message)
        }
        refreshRoot()
    }

    fun checkRoot() = refreshRoot(checkSu = true)
    fun disableOldLaunchers() = rootAction("Oude launcher uitschakelen…") { g.system.takeOver() }
    fun restoreOldLaunchers() = rootAction("Herstellen…") { g.system.restoreOldLaunchers() }
    fun installBootAnimation() = rootAction("Bootanimatie installeren…") { g.system.installBootAnimation() }
    fun restoreBootAnimation() = rootAction("Terugzetten…") { g.system.restoreBootAnimation() }

    /** Junsun-belscherm ('Call Active') uit- of aanzetten. Bellen zelf loopt via de Bluetooth-dienst en blijft werken. */
    fun setVendorCallUi(disabled: Boolean) = busy(if (disabled) "Fabrieks-belscherm uitschakelen…" else "Fabrieks-belscherm terugzetten…") {
        val cmd = if (disabled) "pm disable-user --user 0 $VENDOR_CALL_UI" else "pm enable $VENDOR_CALL_UI"
        val ok = privileged.root(cmd)
        toast(
            if (ok) (if (disabled) "Junsun-belscherm uitgeschakeld." else "Junsun-belscherm staat weer aan.")
            else "Lukt alleen met root. Zonder root: gebruik 'carro-tools' op de PC (optie 3), of zet 'Belscherm boven alles' aan in Carro Telefoon.",
        )
        refreshRoot()
    }

    /**
     * Podofo-modus: alles aan voor het volledige Carro-belscherm op vendor-firmware zonder Telecom
     * (Jancar/Podofo). Forceert het Carro-belscherm (zie CarroApp), houdt Bluetooth-audio actief en
     * hervat muziek automatisch. Zonder overlay-recht vraagt hij dat eerst, want anders komt het
     * belscherm niet boven de fabrieks-popup.
     */
    fun setPodofoMode(on: Boolean) {
        g.prefs.setPodofoMode(on)
        if (on) {
            g.prefs.setBtAudioKeepAlive(true)
            g.prefs.setAutoResume(true)
            if (!g.callOverlay.allowed()) {
                toast("Zet nog 'boven andere apps' aan voor Carro, anders blijft de fabrieks-popup erboven.")
                _openIntent.value = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getApplication<Application>().packageName),
                )
            } else {
                toast("Podofo-modus aan. Het Carro-belscherm neemt nu alle gesprekken over.")
            }
        } else {
            toast("Podofo-modus uit.")
        }
    }

    /** Terug naar standaard: Podofo-modus uit en de normale instellingen terug. */
    fun resetToDefaults() {
        g.prefs.setPodofoMode(false)
        g.prefs.setBtAudioKeepAlive(true)
        g.prefs.setAutoResume(true)
        toast("Standaardinstellingen hersteld.")
    }

    private val _caps = MutableStateFlow(DevCapabilities())
    val caps: StateFlow<DevCapabilities> = _caps.asStateFlow()

    private val _message = MutableStateFlow<Pair<String, Long>?>(null)
    val message: StateFlow<Pair<String, Long>?> = _message.asStateFlow()

    /** Schermen die de gebruiker zelf moet openen (Android staat het automatisch niet toe). */
    private val _openIntent = MutableStateFlow<Intent?>(null)
    val openIntent: StateFlow<Intent?> = _openIntent.asStateFlow()
    fun consumeIntent() { _openIntent.value = null }

    fun toast(t: String) { _message.value = t to System.nanoTime() }

    /** Diagnose als schermpagina's, om te fotograferen en naar support/Claude te sturen. */
    private val _pages = MutableStateFlow<List<List<String>>?>(null)
    val pages: StateFlow<List<List<String>>?> = _pages.asStateFlow()
    fun closePages() { _pages.value = null }

    fun showDiagnostics() = busy("Diagnose verzamelen…") {
        _pages.value = Pages.split(Diagnose(g).collect(), linesPerPage = 30, maxChars = 150)
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            _caps.value = DevCapabilities(privileged.hasSecureSettings, if (RootShell.suBinaryPresent()) RootShell.isRootAvailable() else false, privileged.hasReadLogs)
            _toggles.value = readToggles()
        }
    }

    private suspend fun readToggles(): DevToggles {
        val port = privileged.rootOutput("getprop service.adb.tcp.port")?.trim()
        return DevToggles(
            usbDebugging = privileged.get(Table.GLOBAL, "adb_enabled") == "1",
            wifiAdb = port != null && port != "-1" && port.isNotEmpty() && port != "0",
            stayAwake = (privileged.get(Table.GLOBAL, "stay_on_while_plugged_in")?.toIntOrNull() ?: 0) != 0,
            showTouches = privileged.get(Table.SYSTEM, "show_touches") == "1",
            pointerLocation = privileged.get(Table.SYSTEM, "pointer_location") == "1",
            animationScale = privileged.get(Table.GLOBAL, "animator_duration_scale")?.toFloatOrNull() ?: 1f,
        )
    }

    // ---------------------------------------------------------------- probleemoplossers

    fun runChecks() = busy("Controleren…") {
        _results.value = troubleshooter.runAll().sortedForDisplay()
    }

    fun fix(id: String) = busy("Oplossen…") {
        val (fix, result) = troubleshooter.fix(id) ?: return@busy
        _results.value = _results.value.map { if (it.id == id) result else it }.sortedForDisplay()
        report(fix)
    }

    fun fixAll() = busy("Alles oplossen…") {
        val r = troubleshooter.fixAll()
        _results.value = r.results.sortedForDisplay()
        val parts = buildList {
            if (r.fixed > 0) add("${r.fixed} opgelost")
            if (r.needsUser.isNotEmpty()) add("${r.needsUser.size} vragen een handeling")
            if (r.failed > 0) add("${r.failed} niet gelukt")
        }
        toast(if (parts.isEmpty()) "Niets te repareren — alles in orde." else parts.joinToString(", ") + ".")
        r.needsUser.firstOrNull()?.let { _openIntent.value = it.intent }
    }

    private fun report(f: Check.Fix) = when (f) {
        is Check.Fix.Fixed -> toast(f.message)
        is Check.Fix.Failed -> toast(f.message)
        is Check.Fix.NeedsUser -> { toast(f.message); _openIntent.value = f.intent }
    }

    // ---------------------------------------------------------------- ontwikkelaarsopties

    private fun needPrivilege(): Boolean {
        if (privileged.hasSecureSettings || _caps.value.root == true) return true
        toast("Vereist de PC-installer (geeft Carro systeemrechten) of root.")
        return false
    }

    fun setUsbDebugging(on: Boolean) = setting { privileged.put(Table.GLOBAL, "adb_enabled", if (on) "1" else "0") }
    fun setStayAwake(on: Boolean) = setting { privileged.put(Table.GLOBAL, "stay_on_while_plugged_in", if (on) "7" else "0") }
    fun setShowTouches(on: Boolean) = setting { privileged.put(Table.SYSTEM, "show_touches", if (on) "1" else "0") }
    fun setPointerLocation(on: Boolean) = setting { privileged.put(Table.SYSTEM, "pointer_location", if (on) "1" else "0") }
    fun setAnimationScale(scale: Float) = setting {
        listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale").all { privileged.put(Table.GLOBAL, it, scale.toString()) }
    }

    fun setWifiAdb(on: Boolean) = busy(if (on) "ADB via wifi starten…" else "ADB via wifi stoppen…") {
        val ok = privileged.root(if (on) "setprop service.adb.tcp.port 5555" else "setprop service.adb.tcp.port -1", "stop adbd", "start adbd")
        toast(
            when {
                !ok -> "ADB via wifi vereist root."
                on -> "ADB via wifi aan: adb connect ${ipAddress() ?: "<ip-van-unit>"}:5555"
                else -> "ADB via wifi uit."
            },
        )
        _toggles.value = readToggles()
    }

    private fun setting(block: suspend () -> Boolean) {
        if (!needPrivilege()) return
        viewModelScope.launch(Dispatchers.IO) {
            if (!block()) toast("Wijzigen mislukt.")
            _toggles.value = readToggles()
        }
    }

    // ---------------------------------------------------------------- systeem

    fun reboot(recovery: Boolean = false) = busy("Herstarten…") {
        if (!privileged.root(if (recovery) "reboot recovery" else "svc power reboot || reboot")) toast("Herstarten vereist root. Houd anders de aan/uit-knop ingedrukt of zet het contact uit.")
    }

    fun exportDiagnostics() = busy("Diagnoserapport maken…") {
        val ctx: Context = getApplication()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        val checks = troubleshooter.runAll()
        val log = runCatching {
            if (_caps.value.root == true) privileged.rootOutput("logcat -d -t 1500")
            else ProcessBuilder("logcat", "-d", "-t", "1500").redirectErrorStream(true).start().inputStream.bufferedReader().readText()
        }.getOrNull().orEmpty()
        val text = buildString {
            appendLine("CARRO DIAGNOSE — $stamp")
            appendLine()
            deviceInfo().forEach { (k, v) -> appendLine("$k: $v") }
            appendLine()
            appendLine("== CONTROLES ==")
            checks.forEach { appendLine("[${it.diagnosis.status}] ${it.title} — ${it.diagnosis.detail}") }
            appendLine()
            appendLine("== INSTELLINGEN ==")
            appendLine(g.prefs.state.value.toString())
            appendLine()
            appendLine("== LOGCAT (laatste 1500 regels${if (_caps.value.root != true && !privileged.hasReadLogs) ", alleen Carro" else ""}) ==")
            append(log)
        }
        val where = Privileged.saveToDownloads(ctx, "carro-diagnose-$stamp.txt", "text/plain", text.toByteArray())
        toast("Opgeslagen in $where")
    }

    fun resetLayout() {
        g.prefs.resetLayout()
        g.apps.refresh()
        toast("Indeling teruggezet. De apps worden opnieuw automatisch gekozen bij het openen van het startscherm.")
    }

    fun rerunSetup() {
        g.prefs.setSetupDone(false)
        toast("De installatie-assistent verschijnt bij de volgende keer op het startscherm.")
    }

    fun refreshIcons() {
        g.apps.refresh()
        toast("App-lijst en iconen ververst.")
    }

    // ---- App-beheer: apps verbergen uit de lade (en met root echt uit-/aanzetten)
    data class AppItem(val pkg: String, val label: String, val hidden: Boolean, val system: Boolean)

    private val _apps = MutableStateFlow<List<AppItem>>(emptyList())
    val appList: StateFlow<List<AppItem>> = _apps.asStateFlow()

    fun loadApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = getApplication<Application>().packageManager
            val hidden = g.prefs.state.value.hiddenApps
            val self = getApplication<Application>().packageName
            val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val items = pm.queryIntentActivities(launch, 0).mapNotNull { ri ->
                val pkg = ri.activityInfo.packageName
                if (pkg == self) return@mapNotNull null
                val isSys = (ri.activityInfo.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                AppItem(pkg, ri.loadLabel(pm).toString(), pkg in hidden, isSys)
            }.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
            _apps.value = items
        }
    }

    fun setAppHidden(pkg: String, hidden: Boolean) {
        g.prefs.setAppHidden(pkg, hidden)
        loadApps()
    }

    /** Met root: app echt uit-/inschakelen (verdwijnt dan ook uit Android zelf). */
    fun setAppEnabled(pkg: String, enabled: Boolean) = busy(if (enabled) "App inschakelen…" else "App uitschakelen…") {
        val cmd = if (enabled) "pm enable $pkg" else "pm disable-user --user 0 $pkg"
        if (privileged.root(cmd)) toast(if (enabled) "Ingeschakeld." else "Uitgeschakeld.")
        else toast("Lukt alleen met root. Zonder root: 'Verbergen uit menu' werkt wel.")
        loadApps()
    }

    // ---- Terminal: shell-commando's (via su indien aanwezig, anders gewone rechten)
    private val _term = MutableStateFlow("Carro-terminal. Typ een commando en druk op Uitvoeren.\nMet root draaien commando's als root; anders met gewone app-rechten.\nTip: typ 'sucheck' om te zien of er su-bestanden zijn.\n")
    val terminal: StateFlow<String> = _term.asStateFlow()
    fun clearTerminal() { _term.value = "" }

    fun exportSystem(withApks: Boolean = true) = busy(if (withApks) "Systeem verzamelen… (kan even duren)" else "Info verzamelen…") {
        val r = nl.carroautomotive.launcher.system.SystemExport.export(getApplication(), withApks)
        toast("Opgeslagen: ${r.path}")
    }

    fun runCommand(cmd: String) {
        val c = cmd.trim()
        if (c.isEmpty()) return
        _term.value += "\n$ $c\n"
        viewModelScope.launch(Dispatchers.IO) {
            // Ingebouwde diagnose
            if (c == "sucheck") { _term.value += RootShell.suReport() + "\n"; return@launch }
            val root = RootShell.isRootAvailable()
            // Met root via su, anders gewoon met app-rechten (zodat id/getprop altijd werken)
            val r = if (root) RootShell.run(listOf(c), timeoutMs = 20_000) else RootShell.runShell(c)
            val out = r.output.ifBlank { if (r.ok) "(geen uitvoer)" else "(mislukt, code ${r.exitCode})" }
            _term.value += out.trimEnd() + "\n"
        }
    }

        fun deviceInfo(): List<Pair<String, String>> {
        val ctx: Context = getApplication()
        val dm = ctx.resources.displayMetrics
        val stat = StatFs(Environment.getDataDirectory().path)
        val up = SystemClock.elapsedRealtime() / 60_000
        return listOf(
            "Toestel" to "${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})",
            "Android" to "${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT} · patch ${if (Build.VERSION.SDK_INT >= 23) Build.VERSION.SECURITY_PATCH else "?"}",
            "Platform" to "${Build.HARDWARE} / ${Build.BOARD}",
            "Firmware" to Build.DISPLAY,
            "Scherm" to "${dm.widthPixels}×${dm.heightPixels} px · ${dm.densityDpi} dpi",
            "Opslag vrij" to "${stat.availableBytes / (1024 * 1024)} MB van ${stat.totalBytes / (1024 * 1024)} MB",
            "Aan sinds" to "${up / 60} u ${up % 60} min",
            "IP-adres" to (ipAddress() ?: "–"),
            "Carro Launcher" to "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            "Systeemrechten" to if (privileged.hasSecureSettings) "Ja (via installer)" else "Nee",
            "Root" to when (_caps.value.root) { true -> "Ja"; false -> "Nee"; null -> "Onbekend" },
        )
    }

    @Suppress("DEPRECATION")
    private fun ipAddress(): String? = runCatching {
        val ip = (getApplication<Application>().applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).connectionInfo.ipAddress
        if (ip == 0) null else "${ip and 0xff}.${ip shr 8 and 0xff}.${ip shr 16 and 0xff}.${ip shr 24 and 0xff}"
    }.getOrNull()

    private fun busy(label: String, block: suspend () -> Unit) {
        if (_running.value != null) return
        _running.value = label
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { block() }
            } catch (e: Exception) {
                toast("Fout: ${e.message}")
            } finally {
                _running.value = null
            }
        }
    }

    private class PrefsStore(ctx: Context) : PinGuard.Store {
        private val sp = ctx.getSharedPreferences("carro_dev", Context.MODE_PRIVATE)
        override fun get(key: String): String? = sp.getString(key, null)
        override fun put(key: String, value: String?) { sp.edit().putString(key, value).commit() }
    }

    companion object {
        /** De Bluetooth-UI van Junsun (MT8163) met o.a. de 'Call Active'-popup. */
        const val VENDOR_CALL_UI = "com.autochips.bluetooth"
    }
}
