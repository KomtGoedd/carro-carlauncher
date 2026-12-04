package nl.carroautomotive.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import nl.carroautomotive.launcher.sound.SoundFx
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors

/** Stappen om het Carro-logo zonder root in het fabrieksmenu te kiezen. */
@Composable
fun LogoGuide(fileName: String, onOpenCarSettings: () -> Unit, onClose: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0xCC000000)).pressable(pressedScale = 1f, sound = SoundFx.Kind.BACK) { onClose() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth(0.75f).clip(RoundedCornerShape(32.dp)).background(CarroColors.Surface)
                .pressable(pressedScale = 1f, sound = SoundFx.Kind.TAP) { }.padding(32.dp),
        ) {
            Text("OPSTARTLOGO", style = Carro.type.caption, color = CarroColors.RedOnDark)
            Text("Logo staat klaar", style = Carro.type.headline, color = CarroColors.Text)
            Spacer(Modifier.height(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Step(1, "Open de auto-instellingen (knop hieronder) › Fabrieksinstellingen (code meestal 8888, anders 3368 of 1234) › Logo.")
                Step(2, "Vraagt hij een bestand te kiezen? Carro heeft $fileName in meerdere mappen gezet. Ga via 'Interne opslag' (sdcard) naar de HOOFDMAP, of naar Download, Pictures, DCIM of Logo — daar staat het.")
                Step(3, "Zie je het nog niet? Tik op het vergrootglas (zoeken); sommige menu's tonen pas daarna het bestand (anders de melding 'import logo file first').")
                Step(4, "Kies het Carro-logo en bevestig. Werkt dat niet: Systeem-update › Lokale update met hetzelfde bestand. Bij een volledige herstart verschijnt dan het Carro-logo.")
            }
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.clip(RoundedCornerShape(100.dp)).background(CarroColors.redGradient)
                        .pressable(sound = SoundFx.Kind.OPEN, onClick = onOpenCarSettings).padding(horizontal = 24.dp, vertical = 14.dp),
                ) { Text("Auto-instellingen openen", style = Carro.type.label, color = Color.White) }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.clip(RoundedCornerShape(100.dp)).background(CarroColors.SurfaceHigher)
                        .pressable(sound = SoundFx.Kind.BACK, onClick = onClose).padding(horizontal = 24.dp, vertical = 14.dp),
                ) { Text("Sluiten", style = Carro.type.label, color = CarroColors.Text) }
            }
        }
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(CarroColors.SurfaceHigher), contentAlignment = Alignment.Center) {
            Text("$n", style = Carro.type.label, color = CarroColors.Text)
        }
        Spacer(Modifier.width(14.dp))
        Text(text, style = Carro.type.body, color = CarroColors.TextDim, modifier = Modifier.padding(top = 3.dp))
    }
}
