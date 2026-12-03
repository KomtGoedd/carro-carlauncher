package nl.carroautomotive.launcher.ui.apps

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import nl.carroautomotive.launcher.apps.AppEntry
import nl.carroautomotive.launcher.apps.DefaultApps
import nl.carroautomotive.launcher.ui.components.AppGlyph
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors

/** Lang-indrukken op een app: op een dock-tegel zetten, als standaard kiezen of app-info. */
@Composable
fun AppMenu(
    app: AppEntry,
    dockTitles: List<String>,
    onDock: (Int) -> Unit,
    onRole: (DefaultApps.Role) -> Unit,
    onInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    val pop = remember { Animatable(0.9f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 500f)) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xB3000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = ((pop.value - 0.9f) * 10f).coerceIn(0f, 1f) }
                .width(560.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(CarroColors.SurfaceHigh)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .padding(28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppGlyph(app, Icons.Rounded.Apps, 56.dp)
                Spacer(Modifier.width(16.dp))
                Text(app.label, style = Carro.type.headline, color = CarroColors.Text)
            }
            Spacer(Modifier.height(22.dp))
            Text("OP TEGEL ZETTEN", style = Carro.type.caption, color = CarroColors.TextMuted)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                dockTitles.forEachIndexed { i, t -> Chip("${i + 1} · $t", Modifier.weight(1f)) { onDock(i) } }
            }
            Spacer(Modifier.height(18.dp))
            Text("GEBRUIKEN ALS", style = Carro.type.caption, color = CarroColors.TextMuted)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Navigatie", Modifier.weight(1f)) { onRole(DefaultApps.Role.NAVIGATION) }
                Chip("Muziek", Modifier.weight(1f)) { onRole(DefaultApps.Role.MUSIC) }
                Chip("Telefoon", Modifier.weight(1f)) { onRole(DefaultApps.Role.PHONE) }
                Chip("App-info", Modifier.weight(1f), accent = false) { onInfo() }
            }
        }
    }
}

@Composable
private fun Chip(text: String, modifier: Modifier, accent: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (accent) CarroColors.SurfaceHigher else Color.Transparent)
            .pressable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Carro.type.label, color = CarroColors.Text, maxLines = 1) }
}
