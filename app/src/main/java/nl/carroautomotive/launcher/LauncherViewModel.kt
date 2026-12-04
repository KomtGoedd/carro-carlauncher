package nl.carroautomotive.launcher

import android.app.Application
import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Videocam
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.carroautomotive.launcher.apps.AppEntry
import nl.carroautomotive.launcher.apps.AppRef
import nl.carroautomotive.launcher.apps.byPackage
import nl.carroautomotive.launcher.nav.NavState
import nl.carroautomotive.launcher.carplay.LinkHint
import nl.carroautomotive.launcher.carplay.ProjectionState
import nl.carroautomotive.launcher.phone.Contact
import nl.carroautomotive.launcher.system.QuickState
import nl.carroautomotive.launcher.ui.home.WidgetLayout
import nl.carroautomotive.launcher.nav.NavUi
import nl.carroautomotive.launcher.apps.DefaultApps
import nl.carroautomotive.launcher.core.LauncherSettings
import nl.carroautomotive.launcher.drive.DriveInfo
import nl.carroautomotive.launcher.media.NowPlaying
import nl.carroautomotive.launcher.status.DeviceStatus
import nl.carroautomotive.launcher.system.RootShell
import nl.carroautomotive.launcher.system.SystemActions
import nl.carroautomotive.launcher.carplay.PhoneProjection
import nl.carroautomotive.launcher.ui.home.CarPlayUi
import nl.carroautomotive.launcher.ui.home.Clock
import nl.carroautomotive.launcher.ui.home.DockItem
import nl.carroautomotive.launcher.ui.home.HomeUiState
import nl.carroautomotive.launcher.ui.settings.SystemState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val g = app as CarroApp
    val prefs = g.prefs
    val apps = g.apps
    val media = g.media
    val drive = g.drive
    val system = g.system
    val sound = g.sound

    private val nl = Locale("nl", "NL")

    // ------------------------------------------------------------------ klok

    private val clock: StateFlow<Clock> = flow {
        val time = SimpleDateFormat("HH:mm", nl)
        val date = SimpleDateFormat("EEEE d MMMM", nl)
        while (true) {
            val now = Date()
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            emit(Clock(time.format(now), date.format(now).replaceFirstChar { it.titlecase(nl) }, greeting(hour)))
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Clock("--:--", "", ""))

    // ------------------------------------------------------------------ startscherm

    val carPlay = g.carPlay

    /** App-lade zonder de verborgen apps (Dev Settings › Apps). */
    val visibleApps = combine(apps.apps, prefs.state) { list, s ->
        list.filter { it.packageName !in s.hiddenApps }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val home: StateFlow<HomeUiState> = combine(
        clock, drive.info, media.nowPlaying, media.access, apps.apps, prefs.state, g.status.status, carPlay.phone,
        NavState.nav, g.phoneLink.paused, g.phone.contacts, g.quick.state, ProjectionState.hint,
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val list = arr[4] as List<AppEntry>
        val s = arr[5] as LauncherSettings
        fun find(pkg: String?) = list.byPackage(pkg)
        HomeUiState(
            clock = arr[0] as Clock,
            drive = arr[1] as DriveInfo,
            nowPlaying = arr[2] as NowPlaying?,
            mediaAccess = arr[3] as Boolean,
            navApp = find(s.roleApps[DefaultApps.Role.NAVIGATION]),
            musicApp = find(s.roleApps[DefaultApps.Role.MUSIC]),
            dock = DOCK_DEFAULTS.mapIndexed { i, (role, title) -> DockItem(title, iconFor(role), find(s.dock.getOrNull(i))) },
            status = arr[6] as DeviceStatus,
            carPlay = (arr[12] as LinkHint?).let { hint ->
                val usb = arr[7] as PhoneProjection.Phone?
                CarPlayUi(
                    find(s.roleApps[DefaultApps.Role.CARPLAY]),
                    usb ?: hint?.takeIf { it.connected }?.phone,
                    paused = arr[9] as Boolean,
                    linked = usb != null || hint?.connected == true,
                )
            },
            nav = arr[8] as NavUi?,
            widgets = WidgetLayout.parse(s.widgets),
            favorites = (arr[10] as List<Contact>).filter { it.starred }.take(6),
            quick = arr[11] as QuickState,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyHome())

    // ------------------------------------------------------------------ systeem/installer

    private val _system = MutableStateFlow(SystemState())
    val systemState: StateFlow<SystemState> = _system.asStateFlow()

    private val _message = MutableStateFlow<Message?>(null)
    val message: StateFlow<Message?> = _message.asStateFlow()

    data class Message(val text: String, val error: Boolean, val id: Long = System.nanoTime())

    /** Per dock-tegel de naam van de gekozen app (null = leeg). */
    val dockLabels: StateFlow<List<String?>> = combine(prefs.state, apps.apps) { s, list ->
        s.dock.map { pkg -> pkg?.let { p -> list.byPackage(p)?.label ?: p } }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val roleLabels: StateFlow<Map<DefaultApps.Role, String>> = combine(prefs.state, apps.apps) { s, list ->
        s.roleApps.mapValues { (_, pkg) -> list.byPackage(pkg)?.label ?: pkg }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    init {
        g.phone.refresh() // favorieten voor de widget
        // Eerste keer: kies automatisch de beste apps voor navigatie, muziek en de dock.
        // (ook na 'Indeling terugzetten' in Dev Settings: elke keer dat de app-lijst verandert)
        viewModelScope.launch {
            apps.apps.filter { it.isNotEmpty() }.collect { list -> applyDefaults(list) }
        }
        viewModelScope.launch { prefs.state.map { it.soundEnabled to it.soundVolume }.collect { (on, v) -> sound.enabled = on; sound.volume = v } }
        if (!RootShell.suBinaryPresent()) _system.value = _system.value.copy(root = false)
    }

    private fun applyDefaults(list: List<AppEntry>) {
        if (!prefs.hasRole(DefaultApps.Role.CARPLAY)) {
            // ZLink/CPLink herkennen we ook op app-naam, want pakketnamen verschillen per leverancier
            PhoneProjection.candidates(list.map { it.packageName to it.label }).firstOrNull()?.let { prefs.setRoleApp(DefaultApps.Role.CARPLAY, it) }
        }
        // Update naar 1.2: Carro Telefoon vervangt eenmalig de fabrieks-telefoon-app (daarna vrij te kiezen)
        // 1.5: bellen werkt nu via de Bluetooth-belfunctie; telefoonknop weer naar Carro Telefoon
        if (prefs.firstTime("carro_phone_v15")) prefs.setRoleApp(DefaultApps.Role.PHONE, DefaultApps.CARRO_PHONE)
        if (prefs.firstTime("carro_phone_v12")) {
            val old = prefs.state.value.roleApps[DefaultApps.Role.PHONE]
            prefs.setRoleApp(DefaultApps.Role.PHONE, DefaultApps.CARRO_PHONE)
            prefs.state.value.dock.forEachIndexed { i, pkg -> if (pkg != null && pkg == old) prefs.setDock(i, DefaultApps.CARRO_PHONE) }
        }
        val candidates = list.map { DefaultApps.Candidate(it.packageName, it.component.className, it.label) }
        // Update naar 1.3: keuzes van alleen een pakketnaam die meerdere schermen heeft (bijv. com.ts.MainUI met
        // radio, bluetooth, camera, ...) startten een willekeurig scherm. Kies die opnieuw, nu per scherm.
        if (prefs.firstTime("app_refs_v13")) {
            val multi = list.groupBy { it.packageName }.filterValues { it.size > 1 }.keys - DefaultApps.CARRO_PHONE
            fun ambiguous(v: String?) = AppRef.parse(v)?.let { it.cls == null && it.pkg in multi } == true
            val s = prefs.state.value
            DefaultApps.Role.entries.filter { ambiguous(s.roleApps[it]) }.forEach { role -> prefs.setRoleApp(role, DefaultApps.pickApp(role, candidates)) }
            DOCK_DEFAULTS.forEachIndexed { i, (role, _) -> if (ambiguous(s.dock.getOrNull(i))) prefs.setDock(i, DefaultApps.pickApp(role, candidates)) }
        }
        DefaultApps.Role.entries.filter { it != DefaultApps.Role.CARPLAY }.forEach { role ->
            if (!prefs.hasRole(role)) DefaultApps.pickApp(role, candidates)?.let { prefs.setRoleApp(role, it) }
        }
        DOCK_DEFAULTS.forEachIndexed { i, (role, _) ->
            if (!prefs.hasDockSlot(i)) DefaultApps.pickApp(role, candidates)?.let { prefs.setDock(i, it) }
        }
    }

    fun refreshSystem() {
        viewModelScope.launch(Dispatchers.Default) {
            val plan = runCatching { system.previewTakeover() }.getOrNull()
            val s = prefs.state.value
            _system.value = _system.value.copy(
                isDefaultHome = system.home.isDefaultHome(),
                oldLaunchers = plan?.let { p -> (p.toDisable + p.kept.map { it.packageName }).map(system.home::label) }.orEmpty(),
                keptLaunchers = plan?.kept?.map { system.home.label(it.packageName) }.orEmpty(),
                disabledLaunchers = s.disabledLaunchers.map(system.home::label),
                bootAnimInstalled = s.bootAnimMethod != null,
                locationGranted = drive.hasPermission(),
                mediaAccess = media.hasAccess(),
                deviceInfo = "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.HARDWARE}",
                version = BuildConfig.VERSION_NAME,
                overlayAllowed = android.provider.Settings.canDrawOverlays(getApplication()),
            )
        }
    }

    fun checkRoot() = runBusy("Root controleren…") {
        val ok = RootShell.isRootAvailable(refresh = true)
        _system.value = _system.value.copy(root = ok)
        if (ok) SystemActions.Outcome.Done("Root-toegang beschikbaar.")
        else SystemActions.Outcome.Failed("Geen root-toegang. Gebruik het PC-installer-script voor het uitschakelen van de oude launcher.")
    }

    fun disableOldLaunchers() = runBusy("Oude launcher uitschakelen…") { system.takeOver() }
    fun restoreOldLaunchers() = runBusy("Herstellen…") { system.restoreOldLaunchers() }
    fun installBootAnimation() = runBusy("Bootanimatie installeren…") { system.installBootAnimation() }
    fun restoreBootAnimation() = runBusy("Terugzetten…") { system.restoreBootAnimation() }
    private val _logoGuide = MutableStateFlow(false)
    /** Na het maken van het logo: stappenscherm tonen voor het fabrieksmenu. */
    val logoGuide: StateFlow<Boolean> = _logoGuide.asStateFlow()
    fun closeLogoGuide() { _logoGuide.value = false }
    fun exportBootLogo() = runBusy("Logo maken…") {
        system.exportBootLogo().also { if (it is SystemActions.Outcome.Done) _logoGuide.value = true }
    }

    fun toast(text: String, error: Boolean = false) {
        _message.value = Message(text, error)
    }

    private fun runBusy(label: String, block: suspend () -> SystemActions.Outcome) {
        if (_system.value.busy != null) return
        _system.value = _system.value.copy(busy = label)
        viewModelScope.launch {
            val outcome = runCatching { withContext(Dispatchers.IO) { block() } }
                .getOrElse { SystemActions.Outcome.Failed("Onverwachte fout: ${it.message}") }
            _system.value = _system.value.copy(busy = null)
            when (outcome) {
                is SystemActions.Outcome.Done -> toast(outcome.message)
                is SystemActions.Outcome.Partial -> toast(outcome.message)
                is SystemActions.Outcome.Failed -> toast(outcome.message, error = true)
            }
            if (RootShell.suBinaryPresent()) _system.value = _system.value.copy(root = RootShell.isRootAvailable())
            refreshSystem()
        }
    }

    companion object {
        val DOCK_DEFAULTS = listOf(
            DefaultApps.Role.PHONE to "Telefoon",
            DefaultApps.Role.RADIO to "Radio",
            DefaultApps.Role.CAMERA to "Camera",
            DefaultApps.Role.CAR_SETTINGS to "Auto",
            DefaultApps.Role.VIDEO to "Video",
        )

        fun iconFor(role: DefaultApps.Role) = when (role) {
            DefaultApps.Role.PHONE -> Icons.Rounded.Call
            DefaultApps.Role.RADIO -> Icons.Rounded.Radio
            DefaultApps.Role.CAMERA -> Icons.Rounded.Videocam
            DefaultApps.Role.CAR_SETTINGS -> Icons.Rounded.DirectionsCar
            DefaultApps.Role.VIDEO -> Icons.Rounded.OndemandVideo
            else -> Icons.Rounded.Language
        }

        fun greeting(hour: Int) = when (hour) {
            in 0..5 -> "Goedenacht"
            in 6..11 -> "Goedemorgen"
            in 12..17 -> "Goedemiddag"
            else -> "Goedenavond"
        }

        fun emptyHome() = HomeUiState(
            clock = Clock("--:--", "", ""),
            drive = DriveInfo(),
            nowPlaying = null,
            mediaAccess = false,
            navApp = null,
            musicApp = null,
            dock = DOCK_DEFAULTS.map { (role, title) -> DockItem(title, iconFor(role), null) },
            status = DeviceStatus(),
            carPlay = CarPlayUi(null, null),
        )
    }
}
