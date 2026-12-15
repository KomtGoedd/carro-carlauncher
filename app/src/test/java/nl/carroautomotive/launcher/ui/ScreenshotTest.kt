package nl.carroautomotive.launcher.ui

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalInspectionMode
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import nl.carroautomotive.launcher.LauncherViewModel
import nl.carroautomotive.launcher.apps.AppEntry
import nl.carroautomotive.launcher.apps.DefaultApps
import nl.carroautomotive.launcher.core.LauncherSettings
import nl.carroautomotive.launcher.drive.DriveInfo
import nl.carroautomotive.launcher.media.NowPlaying
import nl.carroautomotive.launcher.status.DeviceStatus
import nl.carroautomotive.launcher.ui.apps.AppDrawer
import nl.carroautomotive.launcher.carplay.PhoneProjection
import nl.carroautomotive.launcher.dev.Check
import nl.carroautomotive.launcher.dev.CheckResult
import nl.carroautomotive.launcher.dev.DevActions
import nl.carroautomotive.launcher.dev.DevCapabilities
import nl.carroautomotive.launcher.dev.DevScreen
import nl.carroautomotive.launcher.dev.DevSection
import nl.carroautomotive.launcher.dev.DevToggles
import nl.carroautomotive.launcher.dev.PinGuard
import nl.carroautomotive.launcher.dev.PinPad
import nl.carroautomotive.launcher.ui.home.CarPlayUi
import nl.carroautomotive.launcher.ui.home.Clock
import nl.carroautomotive.launcher.ui.home.DockItem
import nl.carroautomotive.launcher.ui.home.HomeActions
import nl.carroautomotive.launcher.ui.home.HomeScreen
import nl.carroautomotive.launcher.ui.home.HomeUiState
import nl.carroautomotive.launcher.ui.settings.SettingsActions
import nl.carroautomotive.launcher.ui.settings.SettingsScreen
import nl.carroautomotive.launcher.ui.settings.SystemState
import nl.carroautomotive.launcher.ui.setup.SetupScreen
import nl.carroautomotive.launcher.ui.theme.CarroTheme
import nl.carroautomotive.launcher.phone.BtPhone
import nl.carroautomotive.launcher.phone.CallEntry
import nl.carroautomotive.launcher.phone.CallRoute
import nl.carroautomotive.launcher.phone.CallUi
import nl.carroautomotive.launcher.phone.Contact
import nl.carroautomotive.launcher.phone.PhoneActions
import nl.carroautomotive.launcher.phone.PhoneScreen
import nl.carroautomotive.launcher.phone.PhoneStatus
import nl.carroautomotive.launcher.phone.PhoneTab
import nl.carroautomotive.launcher.phone.PhoneUiState
import nl.carroautomotive.launcher.phone.VendorBt
import org.junit.Rule
import org.junit.Test

/**
 * Pixel-renders van de belangrijkste schermen op een 1280x720-headunit (mdpi).
 * `./gradlew :app:recordPaparazziDebug` schrijft ze naar app/src/test/snapshots/images.
 */
class ScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(
            screenWidth = 1280, screenHeight = 720, xdpi = 160, ydpi = 160,
            density = Density.MEDIUM, orientation = ScreenOrientation.LANDSCAPE, softButtons = false,
        ),
        theme = "android:Theme.Material.NoActionBar",
        maxPercentDifference = 0.5,
    )

    private fun icon(c1: Int, c2: Int, glyph: String): androidx.compose.ui.graphics.ImageBitmap {
        val b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 0f, 128f, 128f, c1, c2, Shader.TileMode.CLAMP) }
        cv.drawRoundRect(RectF(0f, 0f, 128f, 128f), 34f, 34f, p)
        val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 56f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        cv.drawText(glyph, 64f, 84f, t)
        return b.asImageBitmap()
    }

    private fun app(pkg: String, label: String, c1: Long, c2: Long, g: String) =
        AppEntry(pkg, ComponentName(pkg, "$pkg.Main"), label, icon(c1.toInt(), c2.toInt(), g))

    private val maps by lazy { app("com.google.android.apps.maps", "Google Maps", 0xFF34A853, 0xFF1A73E8, "M") }
    private val zlink by lazy { app("com.zjinnova.zlink", "ZLink", 0xFF2B2B2B, 0xFF0A0A0A, "Z") }
    private val spotify by lazy { app("com.spotify.music", "Spotify", 0xFF1ED760, 0xFF128C3F, "S") }
    private val apps by lazy { listOf(
        app("com.syu.bt", "Bluetooth", 0xFF2D7FF9, 0xFF1446A0, "B"),
        app("com.syu.radio", "Radio", 0xFFFF8A00, 0xFFE53900, "R"),
        app("com.syu.camera360", "Camera 360", 0xFF7B61FF, 0xFF4527A0, "C"),
        app("com.junsun.carsettings", "Auto", 0xFF444444, 0xFF222222, "A"),
        app("com.google.android.youtube", "YouTube", 0xFFFF2020, 0xFFB00000, "Y"),
        app("com.android.chrome", "Chrome", 0xFFFBBC04, 0xFFEA4335, "C"),
        maps, spotify,
        app("com.waze", "Waze", 0xFF33CCFF, 0xFF0099DD, "W"),
        app("com.android.settings", "Instellingen", 0xFF5F6368, 0xFF3C4043, "I"),
        app("com.whatsapp", "WhatsApp", 0xFF25D366, 0xFF128C7E, "W"),
        app("com.google.android.apps.youtube.music", "YouTube Music", 0xFFFF0000, 0xFF990000, "M"),
        app("com.syu.music", "Muziek", 0xFFE50000, 0xFF990000, "♪"),
        app("com.syu.video", "Video", 0xFF8E24AA, 0xFF4A148C, "V"),
        app("com.syu.dvr", "Dashcam", 0xFF37474F, 0xFF102027, "D"),
        app("com.android.vending", "Play Store", 0xFF00C853, 0xFF2962FF, "P"),
    ) }

    private fun art(): androidx.compose.ui.graphics.ImageBitmap {
        val b = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b)
        val p = Paint().apply { shader = LinearGradient(0f, 0f, 300f, 300f, 0xFFE50000.toInt(), 0xFF2A0A40.toInt(), Shader.TileMode.CLAMP) }
        cv.drawRect(0f, 0f, 300f, 300f, p)
        val c = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55FFFFFF }
        cv.drawCircle(210f, 90f, 70f, c)
        return b.asImageBitmap()
    }

    private fun state(playing: Boolean = true, access: Boolean = true) = HomeUiState(
        clock = Clock("14:32", "Maandag 30 november", "Goedemiddag"),
        drive = DriveInfo(speedKmh = 87, headingDeg = 48f, hasFix = true, permission = true),
        nowPlaying = if (playing) NowPlaying(
            "com.spotify.music", "Midnight City", "M83", art(), true, 243_000, 98_000, 0, 1f,
        ) else null,
        mediaAccess = access,
        navApp = maps,
        musicApp = spotify,
        dock = LauncherViewModel.DOCK_DEFAULTS.mapIndexed { i, (role, title) ->
            DockItem(title, LauncherViewModel.iconFor(role), apps.getOrNull(i).takeIf { i != 4 })
        },
        carPlay = CarPlayUi(zlink, PhoneProjection.Phone.IPHONE),
        status = DeviceStatus(bluetoothOn = true, bluetoothConnected = true, network = DeviceStatus.Net.WIFI),
    )

    private fun shot(content: @Composable () -> Unit) = paparazzi.snapshot {
        CarroTheme { CompositionLocalProvider(LocalInspectionMode provides true, content = content) }
    }

    @Test fun home_playing() = shot { HomeScreen(state(), HomeActions.None) }

    @Test fun home_firstRun() = shot {
        HomeScreen(
            state(playing = false, access = false).copy(drive = DriveInfo(permission = false), carPlay = CarPlayUi(null, null)),
            HomeActions.None,
        )
    }

    @Test fun appDrawer() = shot {
        HomeScreen(state(), HomeActions.None)
        AppDrawer(apps.sortedBy { it.label }, {}, {}, {})
    }

    /** Lichte modus: labels onder de iconen moeten donker op een lichte achtergrond staan. */
    @Test fun appDrawer_light() {
        nl.carroautomotive.launcher.ui.theme.UiPrefs.light = true
        try {
            shot {
                HomeScreen(state(), HomeActions.None)
                AppDrawer(apps.sortedBy { it.label }, {}, {}, {})
            }
        } finally { nl.carroautomotive.launcher.ui.theme.UiPrefs.light = false }
    }

    private val sys = SystemState(
        isDefaultHome = true, root = true,
        oldLaunchers = listOf("Launcher3", "CarLauncher"), keptLaunchers = listOf("CarLauncher"),
        disabledLaunchers = listOf("Launcher3"), bootAnimInstalled = false,
        locationGranted = true, mediaAccess = false,
        deviceInfo = "Junsun V1 Pro · Android 11 (API 30) · ums512_1h10", version = "1.0.0",
    )

    private val noop = object : SettingsActions {
        override fun close() = Unit
        override fun pickRoleApp(role: DefaultApps.Role) = Unit
        override fun setSound(on: Boolean) = Unit
        override fun setVolume(v: Float) = Unit
        override fun setHaptics(on: Boolean) = Unit
        override fun setImmersive(on: Boolean) = Unit
        override fun makeDefaultHome() = Unit
        override fun disableOldLaunchers() = Unit
        override fun restoreOldLaunchers() = Unit
        override fun installBootAnimation() = Unit
        override fun restoreBootAnimation() = Unit
        override fun exportBootLogo() = Unit
        override fun grantLocation() = Unit
        override fun grantMediaAccess() = Unit
        override fun checkRoot() = Unit
        override fun runSetupAgain() = Unit
        override fun pickDock(index: Int) = Unit
        override fun setCarPlayAutoLaunch(on: Boolean) = Unit
        override fun openDevSettings() = Unit
    }

    @Test fun settings() = shot {
        SettingsScreen(
            LauncherSettings(soundEnabled = true, soundVolume = 0.7f),
            sys,
            mapOf(DefaultApps.Role.NAVIGATION to "Google Maps", DefaultApps.Role.MUSIC to "Spotify", DefaultApps.Role.PHONE to "Bluetooth", DefaultApps.Role.CARPLAY to "ZLink"),
            noop,
            dockTiles = listOf("Telefoon" to "Bluetooth", "Radio" to "Radio", "Camera" to "Camera 360", "Auto" to "Auto", "Video" to null),
        )
    }

    @Test fun setup() = shot {
        SetupScreen(sys.copy(isDefaultHome = false, disabledLaunchers = emptyList(), mediaAccess = false), noop) {}
    }
    private val devNoop = object : DevActions {
        override fun close() = Unit
        override fun runChecks() = Unit
        override fun fix(id: String) = Unit
        override fun fixAll() = Unit
        override fun setUsbDebugging(on: Boolean) = Unit
        override fun setWifiAdb(on: Boolean) = Unit
        override fun setStayAwake(on: Boolean) = Unit
        override fun setShowTouches(on: Boolean) = Unit
        override fun setPointerLocation(on: Boolean) = Unit
        override fun setAnimationScale(scale: Float) = Unit
        override fun openAndroidDeveloperOptions() = Unit
        override fun openAndroidSettings() = Unit
        override fun openCarSettings() = Unit
        override fun exportDiagnostics() = Unit
        override fun reboot() = Unit
        override fun rebootRecovery() = Unit
        override fun restartLauncher() = Unit
        override fun resetLayout() = Unit
        override fun rerunSetup() = Unit
        override fun refreshIcons() = Unit
        override fun changePin() = Unit
        override fun lockNow() = Unit
    }

    private val checkResults = listOf(
        CheckResult("media", "Muziekbediening op het startscherm", Check.Diagnosis(Check.Status.FAIL, "Geen toegang: de muziekkaart blijft leeg.", true)),
        CheckResult("carplay_battery", "CarPlay blijft actief op de achtergrond", Check.Diagnosis(Check.Status.WARN, "Android kan ZLink afsluiten om energie te sparen; draadloos CarPlay kan dan wegvallen.", true)),
        CheckResult("time", "Automatische tijd en tijdzone", Check.Diagnosis(Check.Status.WARN, "Tijd staat handmatig: klok loopt na een accu-loskoppeling verkeerd.", true)),
        CheckResult("home", "Carro is het startscherm", Check.Diagnosis(Check.Status.OK, "Home-knop gaat naar Carro.")),
        CheckResult("carplay_app", "CarPlay-app (ZLink/CPLink)", Check.Diagnosis(Check.Status.OK, "ZLink is gekoppeld aan de CarPlay-tegel.")),
        CheckResult("bluetooth", "Bluetooth (bellen en draadloos CarPlay)", Check.Diagnosis(Check.Status.OK, "Bluetooth staat aan.")),
        CheckResult("storage", "Opslagruimte", Check.Diagnosis(Check.Status.OK, "21 GB vrij.")),
        CheckResult("bootanim", "Carro-opstartanimatie", Check.Diagnosis(Check.Status.SKIPPED, "Niet geïnstalleerd (vereist root).")),
    )

    @Test fun dev_pin() = shot {
        PinPad("Voer de pincode in", "Alleen voor installateurs en service.", { PinGuard.Result.Ok }) {}
    }

    @Test fun dev_troubleshoot() = shot {
        DevScreen(
            DevSection.TROUBLESHOOT, {}, checkResults, null, DevToggles(), DevCapabilities(secureSettings = true, root = false),
            emptyList(), isDefaultPin = true, actions = devNoop,
        )
    }

    @Test fun dev_developer() = shot {
        DevScreen(
            DevSection.DEVELOPER, {}, checkResults, null,
            DevToggles(usbDebugging = true, stayAwake = true, animationScale = 1f), DevCapabilities(secureSettings = true, root = false),
            emptyList(), isDefaultPin = true, actions = devNoop,
        )
    }

    // ------------------------------------------------------------------ Carro Telefoon

    private val now = 1_764_500_000_000L // vaste tijd voor stabiele renders
    private val contacts = listOf(
        Contact(1, "Anouk de Vries", "0612345678", true, null),
        Contact(2, "Bram Jansen", "+31 6 23456789", false, null),
        Contact(3, "Carro Automotive", "0201234567", true, null),
        Contact(4, "Daan Peters", "0634567890", false, null),
        Contact(5, "Fatima El Amrani", "0645678901", true, null),
        Contact(6, "Garage Noord", "0101234567", false, null),
        Contact(7, "Mohamed Karroumi", "0656789012", true, null),
        Contact(8, "Sophie Bakker", "0667890123", false, null),
    )
    private val recents = listOf(
        CallEntry("0612345678", "Anouk de Vries", CallEntry.Type.MISSED, now - 12 * 60_000, 0),
        CallEntry("0612345678", "Anouk de Vries", CallEntry.Type.MISSED, now - 14 * 60_000, 0),
        CallEntry("0201234567", null, CallEntry.Type.OUTGOING, now - 3 * 3_600_000, 320),
        CallEntry("0656789012", "Mohamed Karroumi", CallEntry.Type.INCOMING, now - 26 * 3_600_000, 95),
        CallEntry("0101234567", null, CallEntry.Type.OUTGOING, now - 50 * 3_600_000, 61),
        CallEntry("0645678901", "Fatima El Amrani", CallEntry.Type.REJECTED, now - 75 * 3_600_000, 0),
    )
    private fun phoneState(calls: List<CallUi> = emptyList()) = PhoneUiState(
        status = PhoneStatus(route = CallRoute.ANDROID, isDefaultDialer = true, btPhoneAccounts = 1, contactsAllowed = true, callLogAllowed = true, canCall = true, bluetoothOn = true),
        contacts = contacts, recents = recents,
        phones = listOf(BtPhone("AA", "iPhone van Mo", true), BtPhone("BB", "Galaxy S24", false)),
        calls = calls, nowMs = now,
    )

    @Test fun phone_keypad() = shot { PhoneScreen(phoneState(), PhoneTab.KEYPAD, {}, PhoneActions.None, prefill = "06") }
    @Test fun phone_recents() = shot { PhoneScreen(phoneState(), PhoneTab.RECENTS, {}, PhoneActions.None) }
    @Test fun phone_favorites() = shot { PhoneScreen(phoneState(), PhoneTab.FAVORITES, {}, PhoneActions.None) }
    @Test fun phone_incoming() = shot {
        PhoneScreen(phoneState(listOf(CallUi(1, "0612345678", "Anouk de Vries", CallUi.State.RINGING, 0, true))), PhoneTab.KEYPAD, {}, PhoneActions.None)
    }
    @Test fun phone_active() = shot {
        PhoneScreen(phoneState(listOf(CallUi(1, "0612345678", "Anouk de Vries", CallUi.State.ACTIVE, now, true))), PhoneTab.KEYPAD, {}, PhoneActions.None)
    }
    @Test fun phone_vendorRoute() = shot {
        PhoneScreen(
            phoneState().copy(status = PhoneStatus(route = CallRoute.VENDOR, isDefaultDialer = false, vendor = VendorBt.Screens("com.ts.MainUI", "com.ts.bt.BtDialActivity"), contactsAllowed = true, callLogAllowed = true)),
            PhoneTab.DEVICES, {}, PhoneActions.None,
        )
    }

    // ------------------------------------------------------------------ navigatie + nu speelt

    @Test fun home_navigating() = shot {
        HomeScreen(
            state().copy(
                nav = nl.carroautomotive.launcher.nav.NavUi(
                    nl.carroautomotive.launcher.nav.NavInfo.parse(
                        "com.google.android.apps.maps", "300 m", "Rechtsaf naar Stationsstraat", "14:48 aankomst · 16 min · 11 km", true,
                    )!!,
                    null,
                ),
            ),
            HomeActions.None,
        )
    }

    private val npActions = object : nl.carroautomotive.launcher.ui.media.NowPlayingActions {
        override fun close() = Unit
        override fun playPause() = Unit
        override fun next() = Unit
        override fun previous() = Unit
        override fun seekTo(ms: Long) = Unit
        override fun openSource() = Unit
    }

    @Test fun nowPlaying_bluetooth() = shot {
        nl.carroautomotive.launcher.ui.media.NowPlayingScreen(
            NowPlaying("com.android.bluetooth", "Midnight City", "M83", art(), true, 243_000, 98_000, 0, 1f, album = "Hurry Up, We're Dreaming", isBluetooth = true),
            "Bluetooth · telefoon", npActions,
        )
    }
}
