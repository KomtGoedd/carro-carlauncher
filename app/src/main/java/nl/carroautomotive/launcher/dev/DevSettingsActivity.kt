package nl.carroautomotive.launcher.dev

import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.carroautomotive.launcher.ui.components.pressable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import nl.carroautomotive.launcher.CarroApp
import nl.carroautomotive.launcher.MainActivity
import nl.carroautomotive.launcher.apps.DefaultApps
import nl.carroautomotive.launcher.ui.components.Feedback
import nl.carroautomotive.launcher.ui.components.LocalFeedback
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors
import nl.carroautomotive.launcher.ui.theme.CarroTheme

/**
 * 'Dev Settings' — aparte app (eigen icoon) voor installateurs: ontwikkelaarsopties,
 * automatische probleemoplossers en service-acties. Beveiligd met een pincode en
 * vergrendelt opnieuw zodra je hem verlaat.
 */
class DevSettingsActivity : ComponentActivity() {

    private val vm: DevViewModel by viewModels()

    private enum class Mode { LOCKED, OPEN, PIN_OLD, PIN_NEW, PIN_CONFIRM }

    private var mode by mutableStateOf(Mode.LOCKED)
    private var section by mutableStateOf(DevSection.TROUBLESHOOT)
    private var oldPin = ""
    private var newPin = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sound = (application as CarroApp).sound
        setContent {
            CarroTheme {
                CompositionLocalProvider(LocalFeedback provides Feedback { sound.play(it) }) { Content() }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Content() {
        val results by vm.results.collectAsStateWithLifecycle()
        val running by vm.running.collectAsStateWithLifecycle()
        val toggles by vm.toggles.collectAsStateWithLifecycle()
        val caps by vm.caps.collectAsStateWithLifecycle()
        val message by vm.message.collectAsStateWithLifecycle()
        val pending by vm.openIntent.collectAsStateWithLifecycle()

        LaunchedEffect(pending) {
            pending?.let { runCatching { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }; vm.consumeIntent() }
        }
        BackHandler(mode != Mode.LOCKED) {
            mode = if (mode == Mode.OPEN) Mode.LOCKED.also { finish() } else Mode.OPEN
        }

        Box(Modifier.fillMaxSize().background(CarroColors.Black)) {
            AnimatedContent(
                mode,
                transitionSpec = { (fadeIn(tween(260)) + scaleIn(initialScale = 0.97f)) togetherWith (fadeOut(tween(180)) + scaleOut(targetScale = 1.03f)) },
                label = "devmode",
            ) { m ->
                when (m) {
                    Mode.LOCKED -> PinPad(
                        title = "Voer de pincode in",
                        subtitle = "Alleen voor installateurs en service.",
                        check = { vm.pin.verify(it) },
                        initialLockMs = remember { vm.pin.lockedOutFor() },
                    ) {
                        mode = Mode.OPEN
                        if (vm.results.value.isEmpty()) vm.runChecks()
                        vm.refreshRoot()
                    }
                    Mode.OPEN -> {
                        val root by vm.rootState.collectAsStateWithLifecycle()
                        val apps by vm.appList.collectAsStateWithLifecycle()
                        val term by vm.terminal.collectAsStateWithLifecycle()
                        val prefs by (application as CarroApp).prefs.state.collectAsStateWithLifecycle()
                        DevScreen(
                            section, { section = it }, results, running, toggles, caps,
                            remember(caps) { vm.deviceInfo() }, vm.pin.isDefaultPin, actions, root,
                            apps = apps, terminal = term, hasRoot = root.root == true,
                            podofoMode = prefs.podofoMode,
                        )
                    }
                    Mode.PIN_OLD -> PinPad("Huidige pincode", "Stap 1 van 3", { pin ->
                        vm.pin.verify(pin).also { if (it == PinGuard.Result.Ok) oldPin = pin }
                    }) { mode = Mode.PIN_NEW }
                    Mode.PIN_NEW -> PinPad("Nieuwe pincode", "Stap 2 van 3 — 4 tot 8 cijfers", { pin ->
                        newPin = pin
                        PinGuard.Result.Ok
                    }) { mode = Mode.PIN_CONFIRM }
                    Mode.PIN_CONFIRM -> PinPad("Herhaal nieuwe pincode", "Stap 3 van 3", { pin ->
                        if (pin == newPin && vm.pin.change(oldPin, newPin)) PinGuard.Result.Ok else PinGuard.Result.Wrong(attemptsLeft = -1)
                    }) {
                        oldPin = ""; newPin = ""
                        vm.toast("Pincode gewijzigd.")
                        mode = Mode.OPEN
                    }
                }
            }
            Toast(message, Modifier.align(Alignment.BottomCenter))
            val pages by vm.pages.collectAsStateWithLifecycle()
            AnimatedVisibility(pages != null, enter = fadeIn(), exit = fadeOut()) {
                var last by remember { mutableStateOf(pages) }
                if (pages != null) last = pages
                DiagnosePages(last.orEmpty()) { vm.closePages() }
            }
        }
    }

    /** Rapport in pagina's: groot en scherp genoeg om met de telefoon te fotograferen. */
    @androidx.compose.runtime.Composable
    private fun DiagnosePages(pages: List<List<String>>, onClose: () -> Unit) {
        var page by remember(pages) { mutableStateOf(0) }
        val p = page.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black).padding(horizontal = 20.dp, vertical = 12.dp)) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                Text("CARRO DIAGNOSE  ·  pagina ${p + 1} van ${pages.size}  ·  maak van elke pagina een foto", style = Carro.type.label, color = CarroColors.RedOnDark)
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                listOf("‹ Vorige" to { if (p > 0) page = p - 1 }, "Volgende ›" to { if (p < pages.size - 1) page = p + 1 }, "Sluiten" to onClose).forEach { (label, action) ->
                    Box(
                        Modifier.padding(start = 10.dp).clip(RoundedCornerShape(100.dp)).background(CarroColors.SurfaceHigher)
                            .pressable(sound = nl.carroautomotive.launcher.sound.SoundFx.Kind.TAP) { action() }.padding(horizontal = 22.dp, vertical = 10.dp),
                    ) { Text(label, style = Carro.type.label, color = CarroColors.Text) }
                }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.padding(4.dp))
            pages.getOrNull(p).orEmpty().forEach { line ->
                Text(
                    line.ifEmpty { " " }, color = androidx.compose.ui.graphics.Color.White, maxLines = 1, softWrap = false,
                    style = androidx.compose.ui.text.TextStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 12.5.sp, lineHeight = 19.sp),
                )
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Toast(message: Pair<String, Long>?, modifier: Modifier) {
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(message?.second) {
            if (message != null) { visible = true; delay(4500); visible = false }
        }
        AnimatedVisibility(
            visible && message != null,
            enter = fadeIn() + slideInVertically(spring(dampingRatio = 0.7f)) { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = modifier.padding(bottom = 28.dp),
        ) {
            Box(Modifier.widthIn(max = 760.dp).clip(RoundedCornerShape(20.dp)).background(CarroColors.SurfaceHigher).padding(horizontal = 26.dp, vertical = 16.dp)) {
                Text(message?.first.orEmpty(), style = Carro.type.label, color = CarroColors.Text)
            }
        }
    }

    private val actions = object : DevActions {
        override fun close() { mode = Mode.LOCKED; finish() }
        override fun runChecks() = vm.runChecks()
        override fun fix(id: String) = vm.fix(id)
        override fun fixAll() = vm.fixAll()
        override fun setUsbDebugging(on: Boolean) = vm.setUsbDebugging(on)
        override fun setWifiAdb(on: Boolean) = vm.setWifiAdb(on)
        override fun setStayAwake(on: Boolean) = vm.setStayAwake(on)
        override fun setShowTouches(on: Boolean) = vm.setShowTouches(on)
        override fun setPointerLocation(on: Boolean) = vm.setPointerLocation(on)
        override fun setAnimationScale(scale: Float) = vm.setAnimationScale(scale)
        override fun openAndroidDeveloperOptions() = open(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        override fun openAndroidSettings() = open(Intent(Settings.ACTION_SETTINGS))
        override fun openCarSettings() {
            val g = application as CarroApp
            val pkg = g.prefs.state.value.roleApps[DefaultApps.Role.CAR_SETTINGS]
            val i = pkg?.let { g.apps.launchIntent(it) }
            if (i != null) open(i) else vm.toast("Geen auto-instellingen-app gevonden. Kies er een via Instellingen › Startscherm indelen.")
        }
        override fun exportDiagnostics() = vm.exportDiagnostics()
        override fun exportSystem() = vm.exportSystem(true)
        override fun openBridge() { startActivity(android.content.Intent(this@DevSettingsActivity, nl.carroautomotive.launcher.bridge.BridgeActivity::class.java)) }
        override fun exportInfo() = vm.exportSystem(false)
        override fun checkRoot() = vm.checkRoot()
        override fun disableOldLaunchers() = vm.disableOldLaunchers()
        override fun restoreOldLaunchers() = vm.restoreOldLaunchers()
        override fun installBootAnimation() = vm.installBootAnimation()
        override fun restoreBootAnimation() = vm.restoreBootAnimation()
        override fun setVendorCallUi(disabled: Boolean) = vm.setVendorCallUi(disabled)
        override fun setPodofoMode(on: Boolean) = vm.setPodofoMode(on)
        override fun resetToDefaults() = vm.resetToDefaults()
        override fun loadApps() = vm.loadApps()
        override fun setAppHidden(pkg: String, hidden: Boolean) = vm.setAppHidden(pkg, hidden)
        override fun setAppEnabled(pkg: String, enabled: Boolean) = vm.setAppEnabled(pkg, enabled)
        override fun runCommand(cmd: String) = vm.runCommand(cmd)
        override fun clearTerminal() = vm.clearTerminal()
        override fun showDiagnostics() = vm.showDiagnostics()
        override fun reboot() = vm.reboot()
        override fun rebootRecovery() = vm.reboot(recovery = true)
        override fun restartLauncher() {
            startActivity(Intent(this@DevSettingsActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            finishAffinity()
            Process.killProcess(Process.myPid()) // Android start het startscherm direct opnieuw
        }
        override fun resetLayout() = vm.resetLayout()
        override fun rerunSetup() = vm.rerunSetup()
        override fun refreshIcons() = vm.refreshIcons()
        override fun changePin() { mode = Mode.PIN_OLD }
        override fun lockNow() { mode = Mode.LOCKED }
    }

    private fun open(i: Intent) {
        runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { vm.toast("Kan dit scherm niet openen op deze unit.") }
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }

    private var stoppedAt = 0L

    /**
     * Verlaat je Dev Settings langer dan een minuut (Home, andere app), dan is hij bij terugkomst
     * weer vergrendeld. Kort een Android-scherm openen vanuit een probleemoplosser mag zonder opnieuw de pin.
     */
    override fun onStop() {
        super.onStop()
        stoppedAt = android.os.SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        if (stoppedAt > 0 && android.os.SystemClock.elapsedRealtime() - stoppedAt > RELOCK_AFTER_MS) mode = Mode.LOCKED
    }

    companion object {
        private const val RELOCK_AFTER_MS = 60_000L
    }
}
