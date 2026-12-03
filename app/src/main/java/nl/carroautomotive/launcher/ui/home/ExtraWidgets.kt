package nl.carroautomotive.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.carroautomotive.launcher.sound.SoundFx
import nl.carroautomotive.launcher.ui.components.CarroCard
import nl.carroautomotive.launcher.ui.components.longPress
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors

@Composable
private fun Header(title: String) = Text(title, style = Carro.type.caption, color = CarroColors.RedOnDark)

/** Grote snelheid + kompas: rustig af te lezen tijdens het rijden. */
@Composable
internal fun SpeedometerCard(state: HomeUiState, actions: HomeActions, onEdit: () -> Unit) {
    CarroCard(Modifier.fillMaxSize().longPress(onEdit)) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(24.dp)) {
            val dial = minOf(maxWidth, maxHeight - 60.dp).coerceAtLeast(80.dp)
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth()) { Header("SNELHEID") }
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(dial), contentAlignment = Alignment.Center) {
                    SpeedDial(state.drive.speedKmh, Modifier.fillMaxSize())
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!state.drive.permission) {
                            Text("GPS-toegang geven", style = Carro.type.label, color = CarroColors.RedOnDark, modifier = Modifier.pressable { actions.grantLocation() })
                        } else {
                            Text(state.drive.speedKmh?.toString() ?: "–", style = Carro.type.clock.copy(fontSize = (dial.value * 0.3f).sp), color = CarroColors.Text, maxLines = 1)
                            Text("km/u", style = Carro.type.label, color = CarroColors.TextDim)
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NearMe, null, tint = CarroColors.RedOnDark, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            !state.drive.hasFix -> "GPS zoeken…"
                            state.drive.compass != null -> "Richting ${state.drive.compass}"
                            else -> "GPS actief"
                        },
                        style = Carro.type.body, color = CarroColors.TextDim, maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Favoriete contacten als grote knoppen: één tik = bellen. */
@Composable
internal fun FavoritesCard(state: HomeUiState, actions: HomeActions, onEdit: () -> Unit) {
    CarroCard(Modifier.fillMaxSize().longPress(onEdit)) {
        Column(Modifier.fillMaxSize().padding(22.dp)) {
            Header("FAVORIETEN")
            Spacer(Modifier.height(14.dp))
            if (state.favorites.isEmpty()) {
                Text("Markeer contacten met een ster op je telefoon; ze verschijnen hier om direct te bellen.", style = Carro.type.label, color = CarroColors.TextDim)
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.clip(RoundedCornerShape(100.dp)).background(CarroColors.redGradient).pressable(sound = SoundFx.Kind.OPEN) { actions.openPhone() }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Call, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Telefoon openen", style = Carro.type.label, color = Color.White)
                }
                return@Column
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.favorites.take(4).forEach { c ->
                    Row(
                        Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).background(CarroColors.SurfaceHigh)
                            .pressable(pressedScale = 0.97f, sound = SoundFx.Kind.OPEN) { actions.callNumber(c.number) }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(34.dp).clip(CircleShape).background(CarroColors.accent(0.25f)), contentAlignment = Alignment.Center) {
                            Text(c.name.take(1).uppercase(), style = Carro.type.label, color = Color.White)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(c.name, style = Carro.type.body, color = CarroColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.Star, null, tint = CarroColors.Warning, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

/** Snelinstellingen: alles wat je onderweg wilt aanpassen, zonder door menu's te zoeken. */
@Composable
internal fun QuickCard(state: HomeUiState, actions: HomeActions, onEdit: () -> Unit) {
    val q = state.quick
    CarroCard(Modifier.fillMaxSize().longPress(onEdit)) {
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Header("SNELINSTELLINGEN")
            Stepper(Icons.Rounded.VolumeUp, "Volume", if (q.volumeMax > 0) q.volume.toFloat() / q.volumeMax else 0f, Modifier.weight(1f), { actions.volume(false) }, { actions.volume(true) })
            Stepper(Icons.Rounded.BrightnessHigh, "Helderheid", q.brightness / 255f, Modifier.weight(1f), { actions.brightness(false) }, { actions.brightness(true) })
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickToggle(if (q.wifiOn) Icons.Rounded.Wifi else Icons.Rounded.WifiOff, "Wifi", q.wifiOn, Modifier.weight(1f)) { actions.toggleWifi() }
                QuickToggle(if (q.btOn) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled, "BT", q.btOn, Modifier.weight(1f)) { actions.toggleBluetooth() }
                QuickToggle(Icons.Rounded.DarkMode, "Scherm", false, Modifier.weight(1f)) { actions.screenOff() }
            }
        }
    }
}

@Composable
private fun Stepper(icon: ImageVector, label: String, level: Float, modifier: Modifier, onDown: () -> Unit, onUp: () -> Unit) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CarroColors.SurfaceHigh), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.fillMaxHeight().width(52.dp).pressable(sound = SoundFx.Kind.TAP, onClick = onDown), contentAlignment = Alignment.Center) {
            Icon(if (icon == Icons.Rounded.BrightnessHigh) Icons.Rounded.BrightnessLow else Icons.Rounded.Remove, "$label lager", tint = CarroColors.Text)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = CarroColors.TextDim, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, style = Carro.type.label.copy(fontSize = 12.sp), color = CarroColors.TextDim, maxLines = 1)
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth(0.85f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x22FFFFFF))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(level.coerceIn(0f, 1f)).clip(RoundedCornerShape(3.dp)).background(CarroColors.redGradient))
            }
        }
        Box(Modifier.fillMaxHeight().width(52.dp).pressable(sound = SoundFx.Kind.TAP, onClick = onUp), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, "$label hoger", tint = CarroColors.Text)
        }
    }
}

@Composable
private fun QuickToggle(icon: ImageVector, label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(16.dp))
            .background(if (on) CarroColors.redGradient else Brush.linearGradient(listOf(CarroColors.SurfaceHigh, CarroColors.SurfaceHigh)))
            .pressable(sound = SoundFx.Kind.TOGGLE, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Text(label, style = Carro.type.label.copy(fontSize = 11.sp), color = if (on) Color.White else CarroColors.TextDim, maxLines = 1)
    }
}
