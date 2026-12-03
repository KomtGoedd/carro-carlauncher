package nl.carroautomotive.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import nl.carroautomotive.launcher.sound.SoundFx
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors

/** Kies wat er op een plek van het startscherm staat. */
@Composable
fun WidgetPicker(
    slot: Int,
    current: HomeWidget,
    onPick: (HomeWidget) -> Unit,
    onChooseApp: ((HomeWidget) -> Unit)?,
    onClose: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color(0xCC000000)).pressable(pressedScale = 1f, sound = SoundFx.Kind.BACK) { onClose() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth(0.88f).clip(RoundedCornerShape(32.dp)).background(CarroColors.Surface)
                .pressable(pressedScale = 1f, sound = SoundFx.Kind.TAP) { }.padding(28.dp),
        ) {
            Text("PLEK ${slot + 1}", style = Carro.type.caption, color = CarroColors.RedOnDark)
            Text("Kies een widget", style = Carro.type.headline, color = CarroColors.Text)
            Spacer(Modifier.height(20.dp))
            HomeWidget.entries.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { w ->
                        val sel = w == current
                        Row(
                            Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(CarroColors.SurfaceHigh)
                                .then(if (sel) Modifier.border(2.dp, CarroColors.Red, RoundedCornerShape(20.dp)) else Modifier)
                                .pressable(sound = SoundFx.Kind.OPEN) { onPick(w) }.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(48.dp).clip(CircleShape)
                                    .background(if (sel) CarroColors.redGradient else Brush.linearGradient(listOf(CarroColors.SurfaceHigher, CarroColors.SurfaceHigher))),
                                contentAlignment = Alignment.Center,
                            ) { Icon(w.icon, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(w.title, style = Carro.type.body, color = CarroColors.Text, maxLines = 1)
                                Text(w.description, style = Carro.type.label, color = CarroColors.TextMuted, maxLines = 2)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onChooseApp != null && (current == HomeWidget.NAVIGATION || current == HomeWidget.MEDIA)) {
                    Box(
                        Modifier.clip(RoundedCornerShape(100.dp)).background(CarroColors.SurfaceHigher)
                            .pressable(sound = SoundFx.Kind.OPEN) { onChooseApp(current) }.padding(horizontal = 20.dp, vertical = 12.dp),
                    ) { Text(if (current == HomeWidget.NAVIGATION) "Andere navigatie-app kiezen" else "Andere muziek-app kiezen", style = Carro.type.label, color = CarroColors.Text) }
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.clip(RoundedCornerShape(100.dp)).background(CarroColors.redGradient)
                        .pressable(sound = SoundFx.Kind.BACK) { onClose() }.padding(horizontal = 26.dp, vertical = 12.dp),
                ) { Text("Klaar", style = Carro.type.label, color = Color.White) }
            }
        }
    }
}
