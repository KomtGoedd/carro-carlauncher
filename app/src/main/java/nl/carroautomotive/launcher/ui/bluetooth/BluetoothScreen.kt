package nl.carroautomotive.launcher.ui.bluetooth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.carroautomotive.launcher.bluetooth.BtDev
import nl.carroautomotive.launcher.bluetooth.BtState
import nl.carroautomotive.launcher.sound.SoundFx
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.settings.CarroSwitch
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors

interface BtActions {
    fun close()
    fun setEnabled(on: Boolean)
    fun scan()
    fun pair(address: String)
    fun connect(address: String)
    fun disconnect(address: String)
    fun remove(address: String)
    fun makeVisible()

    companion object {
        val None = object : BtActions {
            override fun close() = Unit
            override fun setEnabled(on: Boolean) = Unit
            override fun scan() = Unit
            override fun pair(address: String) = Unit
            override fun connect(address: String) = Unit
            override fun disconnect(address: String) = Unit
            override fun remove(address: String) = Unit
            override fun makeVisible() = Unit
        }
    }
}

/** Bluetooth zoals het hoort: alles op één scherm, grote knoppen, duidelijke status. */
@Composable
fun BluetoothScreen(state: BtState, actions: BtActions) {
    Row(Modifier.fillMaxSize().background(CarroColors.Black).padding(28.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        // ---------------- links: aan/uit en zichtbaarheid
        Column(Modifier.width(340.dp).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(CarroColors.SurfaceHigh).pressable(sound = SoundFx.Kind.BACK) { actions.close() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Terug", tint = CarroColors.Text) }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("CARRO", style = Carro.type.caption, color = CarroColors.RedOnDark)
                    Text("Bluetooth", style = Carro.type.headline, color = CarroColors.Text)
                }
            }
            Spacer(Modifier.height(24.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(CarroColors.Surface)) {
                Row(
                    Modifier.fillMaxWidth().pressable(pressedScale = 0.98f, sound = SoundFx.Kind.TOGGLE) { actions.setEnabled(!state.enabled) }.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Bluetooth, null, tint = if (state.enabled) CarroColors.Red else CarroColors.TextMuted, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Bluetooth", style = Carro.type.title.copy(fontSize = 19.sp), color = CarroColors.Text)
                        Text(if (state.enabled) "Aan · ${state.unitName.ifBlank { "headunit" }}" else "Uit", style = Carro.type.label, color = CarroColors.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    CarroSwitch(state.enabled)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(CarroColors.Border))
                Row(
                    Modifier.fillMaxWidth().pressable(pressedScale = 0.98f, enabled = state.enabled, sound = SoundFx.Kind.OPEN) { actions.makeVisible() }.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Visibility, null, tint = CarroColors.TextDim, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Zichtbaar maken", style = Carro.type.body, color = CarroColors.Text)
                        Text("2 minuten vindbaar voor een nieuwe telefoon", style = Carro.type.label, color = CarroColors.TextMuted)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "Nieuwe telefoon? Tik op Zoeken en kies hem in de lijst, of maak de headunit zichtbaar en koppel vanaf je telefoon. " +
                    "Bevestig daarna de code op beide schermen.",
                style = Carro.type.label, color = CarroColors.TextDim,
            )
        }

        // ---------------- rechts: apparaten
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Apparaten", style = Carro.type.headline, color = CarroColors.Text)
                Spacer(Modifier.weight(1f))
                ScanButton(state.discovering, enabled = state.enabled) { actions.scan() }
            }
            Spacer(Modifier.height(16.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                item { Caption("GEKOPPELD") }
                if (state.paired.isEmpty()) item { Hint("Nog geen apparaten gekoppeld.") }
                items(state.paired, key = { "p" + it.address }) { d -> PairedRow(d, d.address in state.connecting, actions) }
                item { Spacer(Modifier.height(8.dp)); Caption(if (state.discovering) "BESCHIKBAAR · ZOEKEN…" else "BESCHIKBAAR") }
                if (state.found.isEmpty()) item {
                    Hint(if (state.discovering) "Zoeken naar telefoons in de buurt…" else "Tik op Zoeken om telefoons in de buurt te vinden.")
                }
                items(state.found, key = { "f" + it.address }) { d -> FoundRow(d) { actions.pair(d.address) } }
            }
        }
    }
}

@Composable
private fun Caption(t: String) = Text(t, style = Carro.type.caption, color = CarroColors.TextMuted, modifier = Modifier.padding(start = 6.dp, bottom = 2.dp))

@Composable
private fun Hint(t: String) = Text(t, style = Carro.type.body, color = CarroColors.TextMuted, modifier = Modifier.padding(6.dp))

private fun icon(k: BtDev.Kind): ImageVector = when (k) {
    BtDev.Kind.PHONE -> Icons.Rounded.PhoneAndroid
    BtDev.Kind.AUDIO -> Icons.Rounded.Headphones
    BtDev.Kind.COMPUTER -> Icons.Rounded.Computer
    BtDev.Kind.OTHER -> Icons.Rounded.Bluetooth
}

@Composable
private fun PairedRow(d: BtDev, connecting: Boolean, actions: BtActions) {
    var confirm by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CarroColors.SurfaceHigh)
            .then(if (d.connected) Modifier.border(1.dp, CarroColors.accent(0.5f), RoundedCornerShape(20.dp)) else Modifier)
            .animateContentSize().padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).clip(CircleShape).background(if (d.connected) CarroColors.redGradient else Brush.linearGradient(listOf(CarroColors.SurfaceHigher, CarroColors.SurfaceHigher))),
                contentAlignment = Alignment.Center,
            ) { Icon(icon(d.kind), null, tint = Color.White, modifier = Modifier.size(24.dp)) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(d.displayName, style = Carro.type.title.copy(fontSize = 18.sp), color = CarroColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (connecting && !d.connected) "Verbinden…" else d.statusText, style = Carro.type.label, color = if (d.connected || connecting) CarroColors.RedOnDark else CarroColors.TextDim)
            }
            if (connecting && !d.connected) {
                Text("Verbinden…", style = Carro.type.label, color = CarroColors.RedOnDark, modifier = Modifier.padding(horizontal = 14.dp))
            } else {
                Pill(if (d.connected) "Verbreken" else "Verbinden", primary = !d.connected) {
                    if (d.connected) actions.disconnect(d.address) else actions.connect(d.address)
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(44.dp).clip(CircleShape).pressable(sound = SoundFx.Kind.TAP) { confirm = !confirm },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.DeleteOutline, "Verwijderen", tint = CarroColors.TextDim) }
        }
        AnimatedVisibility(confirm, enter = fadeIn(), exit = fadeOut()) {
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${d.displayName} vergeten?", style = Carro.type.label, color = CarroColors.Text, modifier = Modifier.weight(1f))
                Pill("Annuleren", primary = false) { confirm = false }
                Spacer(Modifier.width(8.dp))
                Pill("Verwijderen", primary = true) { confirm = false; actions.remove(d.address) }
            }
        }
    }
}

@Composable
private fun FoundRow(d: BtDev, onPair: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CarroColors.Surface)
            .pressable(pressedScale = 0.98f, sound = SoundFx.Kind.OPEN, onClick = onPair).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon(d.kind), null, tint = CarroColors.TextDim, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(d.displayName, style = Carro.type.body, color = CarroColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (d.bonding) "Koppelen… bevestig de code" else "Tik om te koppelen", style = Carro.type.label, color = CarroColors.TextMuted)
        }
    }
}

@Composable
private fun Pill(label: String, primary: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(100.dp))
            .background(if (primary) CarroColors.redGradient else Brush.linearGradient(listOf(CarroColors.SurfaceHigher, CarroColors.SurfaceHigher)))
            .pressable(sound = SoundFx.Kind.OPEN, onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp),
    ) { Text(label, style = Carro.type.label, color = if (primary) Color.White else CarroColors.Text) }
}

@Composable
private fun ScanButton(scanning: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val still = LocalInspectionMode.current || !nl.carroautomotive.launcher.ui.theme.UiPrefs.perf.decorative
    val angle = if (scanning && !still) rememberInfiniteTransition(label = "scan").animateFloat(0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "a").value else 0f
    Row(
        Modifier.clip(RoundedCornerShape(100.dp)).background(CarroColors.redGradient)
            .pressable(sound = SoundFx.Kind.OPEN, enabled = enabled, onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (scanning) Icons.Rounded.Refresh else Icons.Rounded.BluetoothSearching, null, tint = Color.White, modifier = Modifier.size(20.dp).rotate(angle))
        Spacer(Modifier.width(8.dp))
        Text(if (scanning) "Zoeken…" else "Zoeken", style = Carro.type.label, color = Color.White)
    }
}
