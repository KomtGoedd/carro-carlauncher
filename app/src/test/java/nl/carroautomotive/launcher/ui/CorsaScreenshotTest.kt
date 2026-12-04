package nl.carroautomotive.launcher.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import nl.carroautomotive.launcher.LauncherViewModel
import nl.carroautomotive.launcher.drive.DriveInfo
import nl.carroautomotive.launcher.media.NowPlaying
import nl.carroautomotive.launcher.ui.home.Clock
import nl.carroautomotive.launcher.ui.home.HomeActions
import nl.carroautomotive.launcher.ui.home.HomeScreen
import nl.carroautomotive.launcher.ui.theme.CarroTheme
import nl.carroautomotive.launcher.ui.theme.Palettes
import nl.carroautomotive.launcher.ui.theme.UiPrefs
import nl.carroautomotive.launcher.ui.theme.Zoom
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** Opel Corsa D: 7 inch, 1024x600, 160 dpi — met zoom 'Groot' (automatische standaard voor dit scherm). */
class CorsaScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(
            screenWidth = 1024, screenHeight = 600, xdpi = 160, ydpi = 160,
            density = Density.MEDIUM, orientation = ScreenOrientation.LANDSCAPE, softButtons = false,
        ),
        theme = "android:Theme.Material.NoActionBar",
    )

    @After fun reset() { UiPrefs.zoom = 1f; UiPrefs.palette = Palettes.default; UiPrefs.light = false }

    private fun home(zoom: Float, theme: String = "carro") = paparazzi.snapshot {
        UiPrefs.zoom = zoom; UiPrefs.palette = Palettes.byId(theme)
        CarroTheme {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                HomeScreen(
                    LauncherViewModel.emptyHome().copy(
                        clock = Clock("14:32", "Dinsdag 1 december", "Goedemiddag"),
                        drive = DriveInfo(speedKmh = 87, headingDeg = 48f, hasFix = true, permission = true),
                        nowPlaying = NowPlaying("com.android.bluetooth", "Midnight City", "M83", null, true, 243_000, 98_000, 0, 1f, isBluetooth = true),
                        mediaAccess = true,
                    ),
                    HomeActions.None,
                )
            }
        }
    }

    @Test fun corsa_zoomLarge() = home(Zoom.LARGE.factor)
    @Test fun corsa_zoomXL() = home(Zoom.XL.factor)
    @Test fun corsa_themeOcean() = home(Zoom.LARGE.factor, "oceaan")

    @Test fun corsa_widgets() = paparazzi.snapshot {
        UiPrefs.zoom = Zoom.LARGE.factor
        CarroTheme {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                HomeScreen(
                    LauncherViewModel.emptyHome().copy(
                        clock = Clock("14:32", "Dinsdag 1 december", "Goedemiddag"),
                        drive = DriveInfo(speedKmh = 87, headingDeg = 48f, hasFix = true, permission = true),
                        widgets = listOf(nl.carroautomotive.launcher.ui.home.HomeWidget.SPEEDOMETER, nl.carroautomotive.launcher.ui.home.HomeWidget.FAVORITES, nl.carroautomotive.launcher.ui.home.HomeWidget.QUICK),
                        favorites = listOf("Anouk de Vries", "Carro Automotive", "Garage Noord").mapIndexed { i, n -> nl.carroautomotive.launcher.phone.Contact(i.toLong(), n, "06", true, null) },
                        quick = nl.carroautomotive.launcher.system.QuickState(volume = 9, volumeMax = 15, brightness = 170, wifiOn = true, btOn = true),
                        carPlay = nl.carroautomotive.launcher.ui.home.CarPlayUi(null, null, paused = true),
                    ),
                    HomeActions.None,
                )
            }
        }
    }

    @Test fun corsa_widgetPicker() = paparazzi.snapshot {
        UiPrefs.zoom = Zoom.LARGE.factor
        CarroTheme {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                nl.carroautomotive.launcher.ui.home.WidgetPicker(1, nl.carroautomotive.launcher.ui.home.HomeWidget.NAVIGATION, {}, {}, {})
            }
        }
    }

    @Test fun corsa_bluetooth() = paparazzi.snapshot {
        UiPrefs.zoom = Zoom.LARGE.factor
        CarroTheme {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                nl.carroautomotive.launcher.ui.bluetooth.BluetoothScreen(
                    nl.carroautomotive.launcher.bluetooth.BtState(
                        enabled = true, unitName = "Carro Corsa", discovering = true,
                        paired = listOf(
                            nl.carroautomotive.launcher.bluetooth.BtDev("1", "iPhone van Mo", nl.carroautomotive.launcher.bluetooth.BtDev.Kind.PHONE, true, calls = true, audio = true),
                            nl.carroautomotive.launcher.bluetooth.BtDev("2", "Galaxy S24", nl.carroautomotive.launcher.bluetooth.BtDev.Kind.PHONE, true, calls = false, audio = false),
                        ),
                        found = listOf(nl.carroautomotive.launcher.bluetooth.BtDev("3", "Pixel 9", nl.carroautomotive.launcher.bluetooth.BtDev.Kind.PHONE, false, false, false)),
                    ),
                    nl.carroautomotive.launcher.ui.bluetooth.BtActions.None,
                )
            }
        }
    }

    @Test fun corsa_logoGuide() = paparazzi.snapshot {
        UiPrefs.zoom = Zoom.LARGE.factor
        CarroTheme { nl.carroautomotive.launcher.ui.settings.LogoGuide("carro_logo_1024x600.bmp", {}, {}) }
    }

    @Test fun corsa_carplayPlaying() = paparazzi.snapshot {
        UiPrefs.zoom = Zoom.LARGE.factor
        CarroTheme {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                HomeScreen(
                    LauncherViewModel.emptyHome().copy(
                        clock = Clock("14:32", "Dinsdag 1 december", "Goedemiddag"),
                        drive = DriveInfo(speedKmh = 52, headingDeg = 48f, hasFix = true, permission = true),
                        nowPlaying = NowPlaying("com.zjinnova.zlink", "Blinding Lights", "The Weeknd", null, true, 200_000, 64_000, 0, 1f, isProjection = true),
                        mediaAccess = true,
                        carPlay = nl.carroautomotive.launcher.ui.home.CarPlayUi(null, nl.carroautomotive.launcher.carplay.PhoneProjection.Phone.IPHONE),
                    ),
                    HomeActions.None,
                )
            }
        }
    }

    @Test fun corsa_light() {
        UiPrefs.light = true
        paparazzi.snapshot {
            UiPrefs.zoom = Zoom.LARGE.factor
            CarroTheme {
                CompositionLocalProvider(LocalInspectionMode provides true) {
                    HomeScreen(
                        LauncherViewModel.emptyHome().copy(
                            clock = Clock("14:32", "Dinsdag 1 december", "Goedemiddag"),
                            drive = DriveInfo(speedKmh = 72, headingDeg = 48f, hasFix = true, permission = true),
                            nowPlaying = NowPlaying("com.android.bluetooth", "Midnight City", "M83", null, true, 243_000, 98_000, 0, 1f, isBluetooth = true),
                            mediaAccess = true,
                        ),
                        HomeActions.None,
                    )
                }
            }
        }
        UiPrefs.light = false
    }
}
