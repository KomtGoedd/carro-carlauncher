package nl.carroautomotive.launcher.ui.components

import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalInspectionMode
import kotlinx.coroutines.delay
import nl.carroautomotive.launcher.ui.theme.UiPrefs

/** Mogen doorlopende sier-animaties nu draaien? (Nooit in previews/screenshots: daar een vast beeld.) */
val ambientMotion: Boolean
    @Composable get() = !LocalInspectionMode.current && UiPrefs.perf.ambient

/**
 * Een oneindig herhalende sier-waarde die alléén animeert als [ambientMotion] aan staat.
 * Anders is het de vaste waarde [still] en wordt er géén frame-lus gestart: dan tekent het scherm
 * niets opnieuw zolang er niets verandert.
 */
@Composable
fun ambientFloat(still: Float, from: Float, to: Float, spec: InfiniteRepeatableSpec<Float>, label: String): State<Float> =
    if (ambientMotion) {
        rememberInfiniteTransition(label = label).animateFloat(from, to, spec, label = label)
    } else {
        remember(still) { ConstState(still) }
    }

private class ConstState(override val value: Float) : State<Float>

/**
 * Een klok die tikt zolang [running] waar is: [fastMs] als doorlopende animaties mogen, anders
 * elke [slowMs]. Hij tikt dus altijd (de tijd van een gesprek of nummer loopt door), alleen in de
 * zuinige standen minder vaak.
 */
@Composable
fun tickingClock(running: Boolean, now: () -> Long, key: Any? = null, fastMs: Long = 500L, slowMs: Long = 1000L): Long {
    val ambient = ambientMotion
    val clock = rememberUpdatedState(now)
    var t by remember { mutableLongStateOf(now()) }
    // [key] wijzigt (bijv. een nieuwe positie van de speler) → meteen opnieuw meten, niet pas bij de volgende tik
    LaunchedEffect(running, ambient, key) {
        t = clock.value()
        val step = if (ambient) fastMs else slowMs
        while (running) {
            // tik precies op de seconde-grens, zodat '0:41' niet onregelmatig verspringt
            delay(step - (clock.value() % step))
            t = clock.value()
        }
    }
    return t
}
