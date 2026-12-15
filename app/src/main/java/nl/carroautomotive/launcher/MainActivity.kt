package nl.carroautomotive.launcher

import android.Manifest
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.compose.runtime.remember
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import nl.carroautomotive.launcher.apps.AppEntry
import nl.carroautomotive.launcher.apps.AppRef
import nl.carroautomotive.launcher.apps.DefaultApps
import nl.carroautomotive.launcher.media.CarroMediaListener
import nl.carroautomotive.launcher.sound.SoundFx
import nl.carroautomotive.launcher.ui.apps.AppDrawer
import nl.carroautomotive.launcher.ui.apps.AppMenu
import nl.carroautomotive.launcher.ui.components.Feedback
import nl.carroautomotive.launcher.ui.components.LocalFeedback
import nl.carroautomotive.launcher.ui.components.LocalHaptics
import nl.carroautomotive.launcher.ui.home.HomeActions
import nl.carroautomotive.launcher.ui.home.HomeScreen
import nl.carroautomotive.launcher.ui.home.RailTab
import nl.carroautomotive.launcher.ui.settings.SettingsActions
import nl.carroautomotive.launcher.ui.settings.SettingsScreen
import nl.carroautomotive.launcher.ui.setup.SetupProgress
import nl.carroautomotive.launcher.ui.setup.SetupScreen
import nl.carroautomotive.launcher.ui.theme.CarroColors
import nl.carroautomotive.launcher.ui.theme.CarroTheme
import nl.carroautomotive.launcher.ui.theme.Carro

class MainActivity : ComponentActivity() {

    private val vm: LauncherViewModel by viewModels()

    /** Wat er over het startscherm ligt. */
    sealed interface Overlay {
        data object None : Overlay
        data object Apps : Overlay
        data object Settings : Overlay
        data object Setup : Overlay
        data object NowPlaying : Overlay
        data object Bluetooth : Overlay
        data class PickWidget(val slot: Int) : Overlay
        data object ScreenOff : Overlay
        data class PickDock(val index: Int, val fromSettings: Boolean = false) : Overlay
        data class PickRole(val role: DefaultApps.Role, val fromSettings: Boolean = false) : Overlay
    }

    private var overlay by mutableStateOf<Overlay>(Overlay.None)
    private var menuApp by mutableStateOf<AppEntry?>(null)

    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.drive.start()
        vm.refreshSystem()
    }
    private val storagePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.exportBootLogo() else vm.toast("Opslag-toestemming nodig om het logo te exporteren.", error = true)
    }

    private val updater get() = (application as CarroApp).updater
    private val phoneLink get() = (application as CarroApp).phoneLink

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        if (!vm.prefs.state.value.setupDone) overlay = Overlay.Setup

        // Nieuwe versie op de update-server: één keer per versie melden
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                updater.state.collect { st ->
                    if (st is nl.carroautomotive.launcher.update.UpdateState.Available && vm.prefs.firstTime("update_seen_${st.manifest.versionCode}")) {
                        vm.toast("Update ${st.manifest.versionName} beschikbaar — installeer via Instellingen › Updates.")
                    }
                }
            }
        }

        // Telefoon aangesloten terwijl het startscherm zichtbaar is → CarPlay-app openen
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.carPlay.attached.collect { phone ->
                    val s = vm.prefs.state.value
                    val pkg = s.roleApps[DefaultApps.Role.CARPLAY]
                    if (s.carPlayAutoLaunch && !phoneLink.paused.value && pkg != null && vm.apps.isInstalled(pkg) && overlay != Overlay.Setup) {
                        vm.toast(if (phone == nl.carroautomotive.launcher.carplay.PhoneProjection.Phone.IPHONE) "iPhone verbonden — CarPlay wordt gestart" else "Telefoon verbonden — Android Auto wordt gestart")
                        delay(900) // laat de melding even zien
                        launchApp(pkg)
                    }
                }
            }
        }

        setContent {
            val settings by vm.prefs.state.collectAsStateWithLifecycle()
            LaunchedEffect(settings.immersive) { applyImmersive(settings.immersive) }
            CarroTheme {
                CompositionLocalProvider(
                    LocalFeedback provides Feedback { vm.sound.play(it) },
                    LocalHaptics provides settings.hapticsEnabled,
                ) { Root() }
            }
        }
    }

    @Composable
    private fun Root() {
        val home by vm.home.collectAsStateWithLifecycle()
        val apps by vm.visibleApps.collectAsStateWithLifecycle()
        val settings by vm.prefs.state.collectAsStateWithLifecycle()
        val system by vm.systemState.collectAsStateWithLifecycle()
        val roleLabels by vm.roleLabels.collectAsStateWithLifecycle()
        val message by vm.message.collectAsStateWithLifecycle()

        // Altijd afvangen: op het startscherm zelf doet 'terug' niets (anders verschijnt het oude fabrieksmenu)
        BackHandler(enabled = true) { if (overlay != Overlay.None || menuApp != null) back() }

        LaunchedEffect(overlay) {
            if (overlay == Overlay.Setup && system.root == null) vm.checkRoot()
        }

        Box(Modifier.fillMaxSize().background(CarroColors.Black)) {
            val tab = when (overlay) {
                Overlay.Apps, is Overlay.PickDock, is Overlay.PickRole -> RailTab.APPS
                Overlay.Settings -> RailTab.SETTINGS
                Overlay.Bluetooth -> RailTab.BLUETOOTH
                else -> RailTab.HOME
            }
            HomeScreen(home, homeActions, tab)

            AnimatedVisibility(
                visible = overlay == Overlay.Apps || overlay is Overlay.PickDock || overlay is Overlay.PickRole,
                enter = fadeIn(tween(220)) + slideInVertically(spring(dampingRatio = 0.85f, stiffness = 420f)) { it / 6 } + scaleIn(initialScale = 0.98f),
                exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 8 },
            ) {
                val o = overlay
                val pickTitle = when (o) {
                    is Overlay.PickDock -> "Tegel ${o.index + 1}: ${LauncherViewModel.DOCK_DEFAULTS[o.index].second}"
                    is Overlay.PickRole -> "Standaard-app voor ${roleName(o.role)}"
                    else -> null
                }
                AppDrawer(
                    apps = apps,
                    pickTitle = pickTitle,
                    onLaunch = { app ->
                        when (o) {
                            is Overlay.PickDock -> { vm.prefs.setDock(o.index, AppRef.of(app).toString()); overlay = afterPick(o.fromSettings) }
                            is Overlay.PickRole -> { vm.prefs.setRoleApp(o.role, AppRef.of(app).toString()); overlay = afterPick(o.fromSettings) }
                            else -> launchEntry(app)
                        }
                    },
                    onLongPress = { if (pickTitle == null) menuApp = it },
                    onClose = { back() },
                    onClear = when (o) {
                        is Overlay.PickDock -> ({ vm.prefs.setDock(o.index, null); overlay = afterPick(o.fromSettings) })
                        is Overlay.PickRole -> ({ vm.prefs.setRoleApp(o.role, null); overlay = afterPick(o.fromSettings) })
                        else -> null
                    },
                )
            }

            AnimatedVisibility(
                visible = overlay == Overlay.Settings,
                enter = fadeIn(tween(200)) + slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = 380f)) { it / 5 },
                exit = fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 6 },
            ) {
                val dockLabels by vm.dockLabels.collectAsStateWithLifecycle()
                val update by updater.state.collectAsStateWithLifecycle()
                SettingsScreen(
                    settings, system, roleLabels, settingsActions,
                    dockTiles = LauncherViewModel.DOCK_DEFAULTS.mapIndexed { i, (_, t) -> t to dockLabels.getOrNull(i) },
                    update = update,
                )
            }

            AnimatedVisibility(
                visible = overlay == Overlay.Bluetooth,
                enter = fadeIn(tween(200)) + slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = 380f)) { it / 5 },
                exit = fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 6 },
            ) {
                val bt by (application as CarroApp).bt.state.collectAsStateWithLifecycle()
                nl.carroautomotive.launcher.ui.bluetooth.BluetoothScreen(bt, btActions)
            }

            AnimatedVisibility(visible = overlay is Overlay.PickWidget, enter = fadeIn(tween(180)), exit = fadeOut(tween(160))) {
                var slot by remember { mutableStateOf(0) }
                (overlay as? Overlay.PickWidget)?.let { slot = it.slot }
                val widgets = nl.carroautomotive.launcher.ui.home.WidgetLayout.parse(settings.widgets)
                nl.carroautomotive.launcher.ui.home.WidgetPicker(
                    slot = slot, current = widgets[slot],
                    onPick = { w -> vm.prefs.setWidgets(nl.carroautomotive.launcher.ui.home.WidgetLayout.format(nl.carroautomotive.launcher.ui.home.WidgetLayout.replace(widgets, slot, w))) },
                    onChooseApp = { w -> overlay = Overlay.PickRole(if (w == nl.carroautomotive.launcher.ui.home.HomeWidget.NAVIGATION) DefaultApps.Role.NAVIGATION else DefaultApps.Role.MUSIC) },
                    onClose = { overlay = Overlay.None },
                )
            }

            val logoGuide by vm.logoGuide.collectAsStateWithLifecycle()
            AnimatedVisibility(visible = logoGuide, enter = fadeIn(tween(200)), exit = fadeOut(tween(160))) {
                nl.carroautomotive.launcher.ui.settings.LogoGuide(
                    fileName = nl.carroautomotive.launcher.system.SystemActions.JUNSUN_LOGO,
                    onOpenCarSettings = { vm.closeLogoGuide(); openRole(DefaultApps.Role.CAR_SETTINGS) },
                    onClose = { vm.closeLogoGuide() },
                )
            }

            // Scherm uit: zwart tot je het scherm aanraakt (handig 's nachts)
            AnimatedVisibility(visible = overlay == Overlay.ScreenOff, enter = fadeIn(tween(500)), exit = fadeOut(tween(250))) {
                Box(
                    Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)
                        .pointerInput(Unit) { detectTapGestures { overlay = Overlay.None } },
                )
            }

            AnimatedVisibility(
                visible = overlay == Overlay.NowPlaying,
                enter = fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(320, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.97f, animationSpec = tween(220)),
            ) {
                val np by vm.media.nowPlaying.collectAsStateWithLifecycle()
                val phone by vm.carPlay.phone.collectAsStateWithLifecycle()
                val source = np?.let { p ->
                    nl.carroautomotive.launcher.media.MediaSource.label(
                        p.isProjection, p.isBluetooth,
                        phone?.let { it == nl.carroautomotive.launcher.carplay.PhoneProjection.Phone.IPHONE },
                        vm.apps.find(p.packageName)?.label,
                    )
                } ?: "Muziek-app"
                nl.carroautomotive.launcher.ui.media.NowPlayingScreen(np, source, nowPlayingActions)
            }

            AnimatedVisibility(
                visible = overlay == Overlay.Setup,
                enter = fadeIn(tween(400)),
                exit = fadeOut(tween(350)) + scaleOut(targetScale = 1.04f, animationSpec = tween(350, easing = FastOutSlowInEasing)),
            ) {
                SetupScreen(system, settingsActions) { finishSetup() }
            }

            menuApp?.let { app ->
                AppMenu(
                    app = app,
                    dockTitles = LauncherViewModel.DOCK_DEFAULTS.map { it.second },
                    onDock = { i -> vm.prefs.setDock(i, AppRef.of(app).toString()); menuApp = null; vm.toast("${app.label} staat nu op tegel ${i + 1}.") },
                    onRole = { r -> vm.prefs.setRoleApp(r, AppRef.of(app).toString()); menuApp = null; vm.toast("${app.label} is nu je ${roleName(r)}-app.") },
                    onInfo = { menuApp = null; startSafely(vm.apps.appInfoIntent(app.packageName)) },
                    onDismiss = { menuApp = null },
                )
            }

            Toast(message, Modifier.align(Alignment.BottomCenter))
        }
    }

    @Composable
    private fun Toast(message: LauncherViewModel.Message?, modifier: Modifier) {
        var visible by androidx.compose.runtime.remember { mutableStateOf(false) }
        LaunchedEffect(message?.id) {
            if (message != null) {
                visible = true
                delay(if (message.text.length > 90) 6500 else 4000)
                visible = false
            }
        }
        AnimatedVisibility(
            visible = visible && message != null,
            enter = fadeIn() + slideInVertically(spring(dampingRatio = 0.7f)) { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = modifier.padding(bottom = 28.dp),
        ) {
            Box(
                Modifier
                    .widthIn(max = 760.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (message?.error == true) CarroColors.RedDark else CarroColors.SurfaceHigher)
                    .padding(horizontal = 26.dp, vertical = 16.dp),
            ) { Text(message?.text.orEmpty(), style = Carro.type.label, color = CarroColors.Text) }
        }
    }

    // ------------------------------------------------------------------ acties

    private val homeActions = object : HomeActions {
        override fun openNavigation() = openRole(DefaultApps.Role.NAVIGATION)
        // Speelt er iets (ook Bluetooth van de telefoon)? Dan het grote Carro-scherm, anders de muziek-app
        override fun openMusic() {
            // Direct naar Bluetooth-muziek (Carro Nu speelt) i.p.v. Spotify; alleen een app openen als er niets speelt én geen BT-telefoon hangt
            val btConnected = (application as CarroApp).bt.state.value.paired.any { it.audio }
            if (vm.media.nowPlaying.value != null || btConnected) overlay = Overlay.NowPlaying else openRole(DefaultApps.Role.MUSIC)
        }
        override fun openPhone() = openRole(DefaultApps.Role.PHONE)
        override fun playPause() = vm.media.playPause()
        override fun next() { vm.media.next() }
        override fun previous() { vm.media.previous() }
        override fun openDock(index: Int) {
            val pkg = vm.prefs.state.value.dock.getOrNull(index)
            if (pkg != null && vm.apps.isInstalled(pkg)) launchApp(pkg) else overlay = Overlay.PickDock(index)
        }
        override fun editDock(index: Int) { overlay = Overlay.PickDock(index) }
        override fun openApps() { overlay = Overlay.Apps }
        override fun openSettings() { overlay = Overlay.Settings }
        override fun grantMediaAccess() = openMediaAccessSettings()
        override fun grantLocation() = requestLocation()
        override fun openCarPlay() {
            if (phoneLink.paused.value) phoneLink.resume()
            openRole(DefaultApps.Role.CARPLAY)
        }
        override fun editWidget(slot: Int) { overlay = Overlay.PickWidget(slot) }
        override fun callNumber(number: String) {
            when (val r = (application as CarroApp).phone.call(number)) {
                nl.carroautomotive.launcher.phone.PhoneRepository.Placed.Ok -> Unit
                is nl.carroautomotive.launcher.phone.PhoneRepository.Placed.Open -> startSafely(r.intent)
                is nl.carroautomotive.launcher.phone.PhoneRepository.Placed.Failed -> vm.toast(r.message, error = true)
            }
        }
        override fun volume(up: Boolean) = (application as CarroApp).quick.volume(up)
        override fun brightness(up: Boolean) {
            (application as CarroApp).quick.brightness(up)?.let { i ->
                vm.toast("Sta 'Systeeminstellingen wijzigen' toe voor Carro om de helderheid te regelen.")
                startSafely(i)
            }
        }
        override fun toggleWifi() { (application as CarroApp).quick.toggleWifi()?.let { startSafely(it) } }
        override fun toggleBluetooth() { val q = (application as CarroApp).quick; (application as CarroApp).bt.setEnabled(!q.state.value.btOn); q.refresh() }
        override fun screenOff() { overlay = Overlay.ScreenOff }
        override fun openBluetooth() { (application as CarroApp).bt.start(); overlay = Overlay.Bluetooth }
        override fun togglePhoneLink() {
            if (phoneLink.paused.value) {
                phoneLink.resume()
                vm.toast("Phone Link staat weer aan.")
            } else {
                val pkg = vm.prefs.state.value.roleApps[DefaultApps.Role.CARPLAY]?.let { nl.carroautomotive.launcher.apps.AppRef.parse(it)?.pkg }
                phoneLink.pause(pkg)
                vm.toast("Phone Link gepauzeerd: wifi blijft aan voor internet. Bellen en muziek via Bluetooth werken gewoon.")
            }
        }
        override fun customize(role: DefaultApps.Role) { overlay = Overlay.PickRole(role) }
    }

    private val settingsActions = object : SettingsActions {
        override fun close() { overlay = Overlay.None }
        override fun pickRoleApp(role: DefaultApps.Role) { overlay = Overlay.PickRole(role, fromSettings = true) }
        override fun pickDock(index: Int) { overlay = Overlay.PickDock(index, fromSettings = true) }
        override fun setCarPlayAutoLaunch(on: Boolean) = vm.prefs.setCarPlayAutoLaunch(on)
        override fun setAutoResume(on: Boolean) = vm.prefs.setAutoResume(on)
        override fun setZoom(zoom: Float) = vm.prefs.setZoom(zoom)
        override fun allowOverlay() { startSafely(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName"))) }
        override fun editWidget(slot: Int) { overlay = Overlay.PickWidget(slot) }
        override fun setTheme(id: String) = vm.prefs.setTheme(id)
        override fun setLight(on: Boolean) = vm.prefs.setLight(on)
        override fun setPerf(id: String) = vm.prefs.setPerf(id)
        override fun setBtAudioKeepAlive(on: Boolean) = vm.prefs.setBtAudioKeepAlive(on)
        override fun setCarroRingtone(on: Boolean) = vm.prefs.setCarroRingtone(on)
        override fun setCallSounds(on: Boolean) = vm.prefs.setCallSounds(on)
        override fun checkUpdate() = updater.check()
        override fun installUpdate() = updater.install()
        override fun openDevSettings() { startSafely(Intent(this@MainActivity, nl.carroautomotive.launcher.dev.DevSettingsActivity::class.java)) }
        override fun setSound(on: Boolean) = vm.prefs.setSound(on)
        private var lastPreview = 0L
        override fun setVolume(v: Float) {
            vm.prefs.setVolume(v)
            vm.sound.volume = v
            // direct horen hoe hard het is (niet bij elke pixel van het schuiven)
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastPreview > 180) { lastPreview = now; vm.sound.play(SoundFx.Kind.TAP) }
        }
        override fun setHaptics(on: Boolean) = vm.prefs.setHaptics(on)
        override fun setImmersive(on: Boolean) = vm.prefs.setImmersive(on)
        override fun makeDefaultHome() = vm.system.home.requestDefaultHome(this@MainActivity, REQ_HOME)
        override fun disableOldLaunchers() = vm.disableOldLaunchers()
        override fun restoreOldLaunchers() = vm.restoreOldLaunchers()
        override fun installBootAnimation() = vm.installBootAnimation()
        override fun restoreBootAnimation() = vm.restoreBootAnimation()
        override fun exportBootLogo() {
            if (Build.VERSION.SDK_INT < 29 &&
                ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
            ) storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            else vm.exportBootLogo()
        }
        override fun grantLocation() = requestLocation()
        override fun grantMediaAccess() = openMediaAccessSettings()
        override fun checkRoot() = vm.checkRoot()
        override fun runSetupAgain() { overlay = Overlay.Setup }
    }

    /** Sluit de assistent, ook als niet alle stappen gelukt zijn. */
    private fun finishSetup() {
        val progress = SetupProgress.of(vm.systemState.value)
        vm.prefs.setSetupDone(true)
        overlay = Overlay.None
        if (!progress.complete) vm.toast("${progress.done} van ${progress.total} stappen klaar. Afronden kan later via Instellingen › Installatie-assistent.")
    }

    private val btActions = object : nl.carroautomotive.launcher.ui.bluetooth.BtActions {
        private val bt get() = (application as CarroApp).bt
        override fun close() { vm.sound.play(SoundFx.Kind.BACK); overlay = Overlay.None }
        override fun setEnabled(on: Boolean) = bt.setEnabled(on)
        override fun scan() = bt.scan()
        override fun pair(address: String) = bt.pair(address)
        override fun connect(address: String) { if (!bt.connect(address)) vm.toast("Verbinden lukte niet. Staat Bluetooth op de telefoon aan en is hij in de buurt?", error = true) }
        override fun disconnect(address: String) { bt.disconnect(address) }
        override fun remove(address: String) { if (!bt.remove(address)) vm.toast("Verwijderen lukte niet op deze headunit.", error = true) }
        override fun makeVisible() { startSafely(bt.discoverableIntent()) }
    }

    private val nowPlayingActions = object : nl.carroautomotive.launcher.ui.media.NowPlayingActions {
        override fun close() { vm.sound.play(SoundFx.Kind.BACK); overlay = Overlay.None }
        override fun playPause() = vm.media.playPause()
        override fun next() { vm.media.next() }
        override fun previous() { vm.media.previous() }
        override fun seekTo(ms: Long) { vm.media.seekTo(ms) }
        override fun openSource() {
            val np = vm.media.nowPlaying.value ?: return openRole(DefaultApps.Role.MUSIC)
            if (np.isBluetooth) {
                val phone = (application as CarroApp).phone
                val v = phone.detectVendor()
                val i = v?.let { phone.open(it, it.music) } ?: return vm.toast("Geen Bluetooth-muziekscherm gevonden op deze headunit.")
                startSafely(i, animation())
            } else launchApp(np.packageName)
        }
    }

    private fun back() {
        vm.sound.play(SoundFx.Kind.BACK)
        when {
            menuApp != null -> menuApp = null
            (overlay as? Overlay.PickRole)?.fromSettings == true || (overlay as? Overlay.PickDock)?.fromSettings == true -> overlay = Overlay.Settings
            overlay == Overlay.Setup -> finishSetup() // Terug = overslaan; nooit vastzitten in de assistent
            else -> overlay = Overlay.None
        }
    }

    private fun roleName(r: DefaultApps.Role) = when (r) {
        DefaultApps.Role.NAVIGATION -> "navigatie"
        DefaultApps.Role.MUSIC -> "muziek"
        DefaultApps.Role.PHONE -> "telefoon"
        DefaultApps.Role.RADIO -> "radio"
        DefaultApps.Role.CAMERA -> "camera"
        DefaultApps.Role.CAR_SETTINGS -> "auto-instellingen"
        DefaultApps.Role.VIDEO -> "video"
        DefaultApps.Role.BROWSER -> "browser"
        DefaultApps.Role.CARPLAY -> "CarPlay"
    }

    private fun afterPick(fromSettings: Boolean): Overlay = if (fromSettings) Overlay.Settings else Overlay.None

    private fun openRole(role: DefaultApps.Role) {
        val pkg = vm.prefs.state.value.roleApps[role]
        when {
            pkg != null && vm.apps.isInstalled(pkg) -> launchApp(pkg)
            else -> overlay = Overlay.PickRole(role)
        }
    }

    /** Start een opgeslagen keuze ([AppRef]: pakket of pakket/scherm). */
    private fun launchApp(ref: String) {
        val r = AppRef.parse(ref) ?: return vm.toast("Deze app kan niet gestart worden.", error = true)
        if (r.pkg == packageName && r.cls == null) {
            startSafely(Intent(this, nl.carroautomotive.launcher.phone.PhoneActivity::class.java), animation()); return
        }
        val intent = vm.apps.launchIntent(ref) ?: return vm.toast("Deze app kan niet gestart worden.", error = true)
        if (startSafely(intent, animation()) && overlay == Overlay.Apps) overlay = Overlay.None
    }

    /** Start precies het aangetikte scherm (Junsun heeft radio, bluetooth, ... in één pakket). */
    private fun launchEntry(app: AppEntry) = launchApp(AppRef.of(app).toString())

    private fun animation() = ActivityOptions.makeCustomAnimation(this, R.anim.carro_app_enter, R.anim.carro_home_exit).toBundle()

    private fun startSafely(intent: Intent, options: Bundle? = null): Boolean = runCatching {
        startActivity(intent, options); true
    }.getOrElse { vm.toast("Openen mislukt: ${it.message}", error = true); false }

    private fun requestLocation() {
        locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    private fun openMediaAccessSettings() {
        val detail = if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(this, CarroMediaListener::class.java).flattenToString())
        } else null
        val candidates = listOfNotNull(detail, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), vm.apps.appInfoIntent(packageName))
        if (candidates.none { runCatching { startActivity(it) }.isSuccess }) {
            vm.toast("Open Instellingen › Apps › Speciale toegang › Meldingstoegang en zet Carro aan.", error = true)
        }
    }

    private fun applyImmersive(on: Boolean) {
        WindowCompat.setDecorFitsSystemWindows(window, !on)
        val c = WindowInsetsControllerCompat(window, window.decorView)
        if (on) {
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            c.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // ------------------------------------------------------------------ levenscyclus

    override fun onResume() {
        super.onResume()
        vm.media.start()
        vm.drive.start()
        vm.refreshSystem()
        applyImmersive(vm.prefs.state.value.immersive)
    }

    override fun onStop() {
        super.onStop()
        vm.drive.stop()
    }

    /** Home-knop terwijl Carro al open is: terug naar het schone startscherm. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME) && overlay != Overlay.Setup) {
            menuApp = null
            overlay = Overlay.None
        }
    }

    @Deprecated("Rol-aanvraag gebruikt nog startActivityForResult voor brede ROM-compatibiliteit")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_HOME) vm.refreshSystem()
    }

    companion object {
        private const val REQ_HOME = 41
    }
}
