package nl.carroautomotive.launcher.dev

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.carroautomotive.launcher.sound.SoundFx
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors

/**
 * Pincode-invoer met groot numeriek toetsenbord (goed te raken in de auto).
 * [check] krijgt de ingevoerde pin en geeft het resultaat; bij fout schudt het scherm.
 */
@Composable
fun PinPad(
    title: String,
    subtitle: String,
    check: suspend (String) -> PinGuard.Result,
    initialLockMs: Long = 0L,
    onSuccess: (String) -> Unit,
) {
    var entered by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var lockedUntil by remember { mutableLongStateOf(if (initialLockMs > 0) System.currentTimeMillis() + initialLockMs else 0L) }
    var secondsLeft by remember { mutableIntStateOf(0) }
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(lockedUntil) {
        while (System.currentTimeMillis() < lockedUntil) {
            secondsLeft = ((lockedUntil - System.currentTimeMillis()) / 1000 + 1).toInt()
            delay(250)
        }
        secondsLeft = 0
    }
    val locked = secondsLeft > 0

    fun submit() {
        if (entered.length < 4 || locked) return
        val pin = entered
        scope.launch {
            when (val r = withContext(Dispatchers.Default) { check(pin) }) {
                PinGuard.Result.Ok -> { error = null; onSuccess(pin) }
                is PinGuard.Result.Wrong -> {
                    error = if (r.attemptsLeft < 0) "Pincodes komen niet overeen — probeer opnieuw"
                    else "Onjuiste pincode — nog ${r.attemptsLeft} ${if (r.attemptsLeft == 1) "poging" else "pogingen"}"
                    entered = ""
                    shake.animateTo(0f, keyframes { durationMillis = 420; -28f at 60; 24f at 140; -16f at 220; 10f at 300; 0f at 420 })
                }
                is PinGuard.Result.LockedOut -> {
                    entered = ""
                    error = "Te veel pogingen"
                    lockedUntil = System.currentTimeMillis() + r.remainingMs
                    shake.animateTo(0f, keyframes { durationMillis = 420; -28f at 60; 24f at 140; 0f at 420 })
                }
            }
        }
    }

    Row(
        Modifier
            .fillMaxSize()
            .background(Brush.horizontalGradient(listOf(CarroColors.accentShade(0.08f), CarroColors.Black)))
            .padding(40.dp),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(CarroColors.redGradient), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text("DEV SETTINGS", style = Carro.type.caption, color = CarroColors.RedOnDark)
            Text(title, style = Carro.type.headline, color = CarroColors.Text)
            Spacer(Modifier.height(8.dp))
            Text(subtitle, style = Carro.type.body, color = CarroColors.TextDim)
            Spacer(Modifier.height(36.dp))
            Row(
                Modifier.graphicsLayer { translationX = shake.value.dp.toPx() },
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                repeat(maxOf(4, entered.length + if (entered.length in 4..7) 1 else 0).coerceAtMost(8)) { i ->
                    val filled = i < entered.length
                    val c by animateColorAsState(if (filled) CarroColors.Red else CarroColors.SurfaceHigher, label = "dot")
                    val s by animateFloatAsState(if (filled) 1f else 0.7f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "dotScale")
                    Box(Modifier.size(22.dp).graphicsLayer { scaleX = s; scaleY = s }.clip(CircleShape).background(c))
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                when {
                    locked -> "Vergrendeld — probeer opnieuw over $secondsLeft s"
                    else -> error ?: " "
                },
                style = Carro.type.label,
                color = if (locked || error != null) CarroColors.RedOnDark else CarroColors.TextMuted,
            )
        }
        Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
            val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("⌫", "0", "OK"))
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { key ->
                        val enabled = !locked && when (key) { "OK" -> entered.length >= 4; "⌫" -> entered.isNotEmpty(); else -> entered.length < 8 }
                        Key(key, enabled) {
                            error = null
                            when (key) {
                                "⌫" -> entered = entered.dropLast(1)
                                "OK" -> submit()
                                else -> entered += key
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Key(key: String, enabled: Boolean, onClick: () -> Unit) {
    val primary = key == "OK"
    Box(
        Modifier
            .size(width = 112.dp, height = 84.dp)
            .clip(CircleShape)
            .background(
                when {
                    primary && enabled -> CarroColors.redGradient
                    else -> Brush.linearGradient(listOf(CarroColors.SurfaceHigh, CarroColors.SurfaceHigh))
                },
            )
            .graphicsLayer { alpha = if (enabled) 1f else 0.35f }
            .pressable(sound = if (primary) SoundFx.Kind.OPEN else SoundFx.Kind.TAP, pressedScale = 0.9f, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when (key) {
            "⌫" -> Icon(Icons.Rounded.Backspace, "Wissen", tint = CarroColors.Text, modifier = Modifier.size(28.dp))
            "OK" -> Icon(Icons.Rounded.ArrowForward, "Bevestigen", tint = Color.White, modifier = Modifier.size(30.dp))
            else -> Text(key, style = Carro.type.headline.copy(fontSize = 32.sp), color = CarroColors.Text)
        }
    }
}

