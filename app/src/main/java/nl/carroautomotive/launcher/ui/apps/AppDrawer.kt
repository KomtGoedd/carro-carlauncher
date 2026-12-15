package nl.carroautomotive.launcher.ui.apps

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import nl.carroautomotive.launcher.apps.AppEntry
import nl.carroautomotive.launcher.sound.SoundFx
import nl.carroautomotive.launcher.ui.components.AppGlyph
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors

/**
 * Volledig-scherm app-overzicht. In 'kies'-modus ([pickTitle] gezet) dient hij als app-kiezer
 * voor dock-tegels en standaard-apps.
 */
@Composable
fun AppDrawer(
    apps: List<AppEntry>,
    onLaunch: (AppEntry) -> Unit,
    onLongPress: (AppEntry) -> Unit,
    onClose: () -> Unit,
    pickTitle: String? = null,
    onClear: (() -> Unit)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) || it.packageName.contains(q) }
    }
    Column(
        Modifier
            .fillMaxSize()
            // Achtergrond volgt het thema: vast zwart gaf in de lichte modus donkere labels op zwart.
            .background(CarroColors.Black.copy(alpha = 0.97f))
            .padding(horizontal = 36.dp, vertical = 24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(if (pickTitle != null) "KIES EEN APP" else "ALLE APPS", style = Carro.type.caption, color = CarroColors.RedOnDark)
                Spacer(Modifier.height(4.dp))
                Text(pickTitle ?: "${apps.size} apps", style = Carro.type.headline, color = CarroColors.Text)
            }
            Spacer(Modifier.width(32.dp))
            SearchField(query, { query = it }, Modifier.weight(1f))
            Spacer(Modifier.width(16.dp))
            if (onClear != null) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(CarroColors.SurfaceHigh)
                        .pressable(sound = SoundFx.Kind.TOGGLE) { onClear() }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) { Text("Leegmaken", style = Carro.type.label, color = CarroColors.TextDim) }
                Spacer(Modifier.width(12.dp))
            }
            Box(
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(CarroColors.SurfaceHigh)
                    .pressable(sound = SoundFx.Kind.BACK) { onClose() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, "Sluiten", tint = CarroColors.Text, modifier = Modifier.size(28.dp)) }
        }
        Spacer(Modifier.height(20.dp))
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (apps.isEmpty()) "Apps laden…" else "Geen apps gevonden voor “$query”", style = Carro.type.body, color = CarroColors.TextDim)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(132.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(filtered, key = { _, a -> a.component.flattenToShortString() }) { i, app ->
                    AppCell(app, i, { onLaunch(app) }, { onLongPress(app) })
                }
            }
        }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier) {
    Row(
        modifier
            .height(56.dp)
            .clip(RoundedCornerShape(100.dp))
            .background(CarroColors.SurfaceHigh)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = CarroColors.TextDim, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text("Zoek een app", style = Carro.type.body, color = CarroColors.TextMuted)
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true,
                textStyle = Carro.type.body.copy(color = CarroColors.Text, fontSize = 18.sp),
                cursorBrush = SolidColor(CarroColors.Red),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                Icons.Rounded.Close, "Wissen", tint = CarroColors.TextDim,
                modifier = Modifier.size(24.dp).pressable(sound = SoundFx.Kind.BACK) { onChange("") },
            )
        }
    }
}

@Composable
private fun AppCell(app: AppEntry, index: Int, onClick: () -> Unit, onLongClick: () -> Unit) {
    val still = LocalInspectionMode.current
    val appear = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!still) {
            delay((index.coerceAtMost(24) * 14L))
            appear.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        }
    }
    Column(
        Modifier
            .graphicsLayer {
                alpha = appear.value
                translationY = (1 - appear.value) * 24.dp.toPx()
            }
            .clip(RoundedCornerShape(20.dp))
            .pressable(sound = SoundFx.Kind.OPEN, onLongClick = onLongClick, onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppGlyph(app, Icons.Rounded.Apps, 64.dp)
        Spacer(Modifier.height(10.dp))
        Text(
            app.label, style = Carro.type.label, color = CarroColors.Text, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(),
        )
    }
}
