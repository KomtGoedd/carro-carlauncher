package nl.carroautomotive.launcher.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import nl.carroautomotive.launcher.LauncherViewModel
import nl.carroautomotive.launcher.ui.home.Clock
import nl.carroautomotive.launcher.ui.home.HomeActions
import nl.carroautomotive.launcher.ui.home.HomeScreen
import nl.carroautomotive.launcher.ui.theme.CarroTheme
import org.junit.Rule
import org.junit.Test

/**
 * Zoals de Junsun in de Opel Corsa: 1280x720 pixels maar met hoge schermschaal (240 dpi).
 * Zonder schalen zou alles 1,5x te groot zijn (afgekapte klok); nu moet het er identiek uitzien.
 */
class HighDensityScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(
            screenWidth = 1280, screenHeight = 720, xdpi = 240, ydpi = 240,
            density = Density.HIGH, orientation = ScreenOrientation.LANDSCAPE, softButtons = false,
        ),
        theme = "android:Theme.Material.NoActionBar",
    )

    @Test fun home_hdpi() = paparazzi.snapshot {
        CarroTheme {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                HomeScreen(LauncherViewModel.emptyHome().copy(clock = Clock("04:29", "Dinsdag 1 december", "Goedenacht")), HomeActions.None)
            }
        }
    }
}
