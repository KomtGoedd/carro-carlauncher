package nl.carroautomotive.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import nl.carroautomotive.launcher.apps.AppEntry
import nl.carroautomotive.launcher.ui.theme.CarroColors
import nl.carroautomotive.launcher.ui.theme.CarroShapes

/**
 * Basiskaart: zacht verloop, subtiele rand, grote afronding. Wat tot aan de rand tekent (kaart,
 * hoes) hoort in [backdrop]: dat krijgt afgeronde hoeken zonder clip (zie Rounded.kt).
 */
@Composable
fun CarroCard(
    modifier: Modifier = Modifier,
    radius: Dp = CarroShapes.card,
    backdrop: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier
            .background(CarroColors.cardGradient, shape)
            .border(1.dp, CarroColors.BorderSoft, shape),
    ) {
        if (backdrop != null) Box(Modifier.matchParentSize().roundedLayer(shape), content = backdrop)
        content()
    }
}

/** App-icoon, of een strak lijn-icoon als er (nog) geen app gekozen is. */
@Composable
fun AppGlyph(app: AppEntry?, fallback: ImageVector, size: Dp, tint: Color = CarroColors.Text) {
    val icon = app?.icon
    if (icon != null) {
        Image(icon, contentDescription = app.label, modifier = Modifier.size(size))
    } else {
        Box(
            Modifier
                .size(size)
                .background(CarroColors.SurfaceHigher, RoundedCornerShape(size * 0.28f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(fallback, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.52f))
        }
    }
}

/** Binnenkomst-animatie: elk element komt met kleine vertraging omhoog en fadet in. */
@Composable
fun EnterBox(index: Int, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val inPreview = LocalInspectionMode.current || !nl.carroautomotive.launcher.ui.theme.UiPrefs.perf.decorative
    val progress = remember { Animatable(if (inPreview) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!inPreview) {
            delay(60L * index)
            progress.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
    }
    Box(
        modifier.graphicsLayer {
            val p = progress.value
            alpha = p
            translationY = (1f - p) * 36.dp.toPx()
            scaleX = 0.97f + 0.03f * p
            scaleY = 0.97f + 0.03f * p
        },
        content = content,
    )
}
