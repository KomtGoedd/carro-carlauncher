package nl.carroautomotive.launcher.ui.theme

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Carro is ontworpen op 1280x720. Headunits draaien met allerlei schermschalen (dpi), waardoor
 * alles te groot of te klein wordt. Hiermee past het ontwerp altijd precies op het scherm.
 */
object DesignScale {
    const val WIDTH = 1280f
    const val HEIGHT = 720f

    /** [zoom] > 1 maakt alles evenredig groter (het ontwerp krijgt dan minder 'ruimte' in dp). */
    fun factor(widthPx: Int, heightPx: Int, zoom: Float = 1f): Float =
        if (widthPx <= 0 || heightPx <= 0) 1f else minOf(widthPx / WIDTH, heightPx / HEIGHT) * zoom
}

@Composable
fun ScaledToDesign(content: @Composable () -> Unit) {
    BoxWithConstraints {
        val f = DesignScale.factor(constraints.maxWidth, constraints.maxHeight, UiPrefs.zoom)
        CompositionLocalProvider(LocalDensity provides Density(f, fontScale = 1f), content = content)
    }
}
