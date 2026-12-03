package nl.carroautomotive.launcher.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import nl.carroautomotive.launcher.sound.SoundFx

/** Centrale feedback (geluid + trilling) zodat elke knop hetzelfde 'premium' gevoel heeft. */
fun interface Feedback {
    fun play(kind: SoundFx.Kind)
}

val LocalFeedback = staticCompositionLocalOf { Feedback { } }
val LocalHaptics = staticCompositionLocalOf { true }

/**
 * Drukbare modifier: veert zacht in (schaal + dimmen), speelt het Carro-tikgeluid
 * en geeft een korte haptische tik. Ondersteunt lang-indrukken.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.pressable(
    sound: SoundFx.Kind = SoundFx.Kind.TAP,
    pressedScale: Float = 0.95f,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = if (pressed) Spring.StiffnessHigh else Spring.StiffnessMediumLow),
        label = "pressScale",
    )
    val dim by animateFloatAsState(if (pressed) 0.82f else 1f, spring(stiffness = Spring.StiffnessHigh), label = "pressDim")
    val feedback = LocalFeedback.current
    val haptics = LocalHaptics.current
    val view = LocalView.current
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            alpha = dim
        }
        .combinedClickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onLongClick = onLongClick?.let { lc ->
                {
                    if (haptics) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    feedback.play(SoundFx.Kind.TOGGLE)
                    lc()
                }
            },
            onClick = {
                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                feedback.play(sound)
                onClick()
            },
        )
}

/** Alleen lang indrukken (voor kaarten zonder tik-actie, zoals de klok): opent bijv. de widgetkiezer. */
fun Modifier.longPress(onLongPress: () -> Unit): Modifier = composed {
    val feedback = LocalFeedback.current
    val haptics = LocalHaptics.current
    val view = LocalView.current
    pointerInput(Unit) {
        detectTapGestures(onLongPress = {
            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            feedback.play(SoundFx.Kind.TOGGLE)
            onLongPress()
        })
    }
}

@Composable
fun rememberFeedback(fx: SoundFx?): Feedback = remember(fx) { Feedback { k -> fx?.play(k) } }
