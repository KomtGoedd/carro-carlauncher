package nl.carroautomotive.launcher.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Straight
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material.icons.rounded.RoundaboutRight
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import nl.carroautomotive.launcher.R
import nl.carroautomotive.launcher.apps.DefaultApps
import nl.carroautomotive.launcher.carplay.PhoneProjection
import nl.carroautomotive.launcher.media.NowPlaying
import nl.carroautomotive.launcher.sound.SoundFx
import nl.carroautomotive.launcher.status.DeviceStatus
import androidx.compose.animation.core.snap
import nl.carroautomotive.launcher.ui.components.AppGlyph
import nl.carroautomotive.launcher.ui.components.ambientFloat
import nl.carroautomotive.launcher.ui.components.ambientMotion
import nl.carroautomotive.launcher.ui.components.tickingClock
import nl.carroautomotive.launcher.ui.components.CarroCard
import nl.carroautomotive.launcher.ui.components.RoundedImage
import nl.carroautomotive.launcher.ui.components.EnterBox
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.components.longPress
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors
import nl.carroautomotive.launcher.ui.theme.CarroShapes

enum class RailTab { HOME, NAV, MUSIC, PHONE, BLUETOOTH, APPS, SETTINGS }

@Composable
fun HomeScreen(state: HomeUiState, actions: HomeActions, activeTab: RailTab = RailTab.HOME) {
    Row(
        Modifier
            .fillMaxSize()
            .background(CarroColors.Black)
            .drawBehind {
                // subtiele rode sfeerverlichting linksonder, zoals in het interieur
                drawCircle(
                    Brush.radialGradient(listOf(CarroColors.accent(0.13f), Color.Transparent), center = Offset(0f, size.height), radius = size.height * 0.9f),
                    radius = size.height * 0.9f, center = Offset(0f, size.height),
                )
            },
    ) {
        SideRail(activeTab, actions)
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = 8.dp, end = 24.dp, top = 16.dp, bottom = 20.dp),
        ) {
            StatusStrip(state)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                // Drie vrij te kiezen widgets. Tijdens navigeren krijgt de navigatiekaart meer ruimte.
                val navigating = state.nav != null && HomeWidget.NAVIGATION in state.widgets
                state.widgets.forEachIndexed { slot, w ->
                    val base = when (w) { HomeWidget.CLOCK -> 0.92f; HomeWidget.NAVIGATION, HomeWidget.MEDIA -> 1.1f; else -> 1f }
                    val target = when {
                        !navigating -> base
                        w == HomeWidget.NAVIGATION -> 1.55f
                        else -> base * 0.87f
                    }
                    val weight by animateFloatAsState(target, spring(stiffness = 300f), label = "w$slot")
                    EnterBox(slot, Modifier.weight(weight).fillMaxHeight()) {
                        androidx.compose.animation.Crossfade(w, label = "widget$slot") { kind ->
                            val onEdit = { actions.editWidget(slot) }
                            when (kind) {
                                HomeWidget.CLOCK -> ClockDriveCard(state, actions, onEdit)
                                HomeWidget.NAVIGATION -> NavigationCard(state, actions, onEdit)
                                HomeWidget.MEDIA -> MediaCard(state, actions, onEdit)
                                HomeWidget.SPEEDOMETER -> SpeedometerCard(state, actions, onEdit)
                                HomeWidget.FAVORITES -> FavoritesCard(state, actions, onEdit)
                                HomeWidget.QUICK -> QuickCard(state, actions, onEdit)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            EnterBox(3, Modifier.fillMaxWidth().height(112.dp)) { Dock(state, actions) }
        }
    }
}

// ----------------------------------------------------------------------------- rail

@Composable
private fun SideRail(active: RailTab, actions: HomeActions) {
    val items = listOf(
        Triple(RailTab.HOME, Icons.Rounded.Home, "Home"),
        Triple(RailTab.NAV, Icons.Rounded.Navigation, "Navigatie"),
        Triple(RailTab.MUSIC, Icons.Rounded.MusicNote, "Muziek"),
        Triple(RailTab.PHONE, Icons.Rounded.Call, "Telefoon"),
        Triple(RailTab.BLUETOOTH, Icons.Rounded.Bluetooth, "Bluetooth"),
        Triple(RailTab.APPS, Icons.Rounded.Apps, "Apps"),
    )
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxHeight().width(104.dp).background(if (nl.carroautomotive.launcher.ui.theme.UiPrefs.light) Color(0xFF14171C) else Color.Transparent)) {
    // Knophoogte past zich aan de schermhoogte aan (grote zoom = minder ruimte)
    val itemH = ((maxHeight - 190.dp) / items.size).coerceIn(50.dp, 72.dp)
    Column(
        Modifier
            .fillMaxHeight()
            .width(104.dp)
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(R.drawable.carro_logo), contentDescription = "Carro Automotive",
            modifier = Modifier.width(88.dp),
            contentScale = ContentScale.FillWidth,
        )
        Spacer(Modifier.weight(1f))
        val activeIndex = items.indexOfFirst { it.first == active }.coerceAtLeast(0)
        val indicatorY by animateDpAsState(itemH * activeIndex, spring(dampingRatio = 0.72f, stiffness = 380f), label = "railIndicator")
        Box {
            // geanimeerde actief-indicator (rode pil met gloed)
            Box(
                Modifier
                    .offset(y = indicatorY)
                    .size(64.dp, itemH)
                    .padding(vertical = 4.dp)
                    .align(Alignment.TopCenter)
                    .drawBehind {
                        drawRoundRect(
                            Brush.radialGradient(listOf(CarroColors.RedGlow, Color.Transparent), radius = size.maxDimension),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(22.dp.toPx()),
                        )
                    }
                    .background(Brush.verticalGradient(listOf(CarroColors.RedLight, CarroColors.Red, CarroColors.RedDark)), RoundedCornerShape(20.dp)),
            )
            Column {
                items.forEach { (tab, icon, label) ->
                    Box(
                        Modifier
                            .size(64.dp, itemH)
                            .pressable(
                                sound = if (tab == RailTab.HOME) SoundFx.Kind.TAP else SoundFx.Kind.OPEN,
                                onLongClick = when (tab) {
                                    RailTab.NAV -> ({ actions.customize(DefaultApps.Role.NAVIGATION) })
                                    RailTab.MUSIC -> ({ actions.customize(DefaultApps.Role.MUSIC) })
                                    RailTab.PHONE -> ({ actions.customize(DefaultApps.Role.PHONE) })
                                    else -> null
                                },
                            ) {
                                when (tab) {
                                    RailTab.HOME -> Unit
                                    RailTab.NAV -> actions.openNavigation()
                                    RailTab.MUSIC -> actions.openMusic()
                                    RailTab.PHONE -> actions.openPhone()
                                    RailTab.BLUETOOTH -> actions.openBluetooth()
                                    RailTab.APPS -> actions.openApps()
                                    RailTab.SETTINGS -> actions.openSettings()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        val tint by animateFloatAsState(if (tab == active) 1f else 0.55f, tween(250), label = "tint")
                        Icon(icon, contentDescription = label, tint = Color.White.copy(alpha = tint), modifier = Modifier.size(30.dp))
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .size(56.dp)
                .background(if (active == RailTab.SETTINGS) CarroColors.Red else CarroColors.SurfaceHigh, CircleShape)
                .pressable(sound = SoundFx.Kind.OPEN) { actions.openSettings() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Settings, contentDescription = "Instellingen", tint = CarroColors.TextDim, modifier = Modifier.size(26.dp))
        }
    }
}
}

// ----------------------------------------------------------------------------- status

@Composable
private fun StatusStrip(state: HomeUiState) {
    Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(state.clock.greeting, style = Carro.type.title, color = CarroColors.Text)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(5.dp).background(CarroColors.Red, CircleShape))
        Spacer(Modifier.width(12.dp))
        Text(state.clock.date, style = Carro.type.label, color = CarroColors.TextDim)
        Spacer(Modifier.weight(1f))
        StatusIcons(state.status)
    }
}

@Composable
private fun StatusIcons(s: DeviceStatus) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (s.bluetoothOn) {
            Icon(
                if (s.bluetoothConnected) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
                contentDescription = "Bluetooth",
                tint = if (s.bluetoothConnected) CarroColors.Text else CarroColors.TextMuted,
                modifier = Modifier.size(22.dp),
            )
        }
        when (s.network) {
            DeviceStatus.Net.WIFI -> Icon(Icons.Rounded.Wifi, "Wifi", tint = CarroColors.Text, modifier = Modifier.size(22.dp))
            DeviceStatus.Net.CELLULAR -> Icon(Icons.Rounded.SignalCellularAlt, "Mobiel", tint = CarroColors.Text, modifier = Modifier.size(22.dp))
            DeviceStatus.Net.OTHER -> Icon(Icons.Rounded.Wifi, "Netwerk", tint = CarroColors.TextDim, modifier = Modifier.size(22.dp))
            DeviceStatus.Net.NONE -> Icon(Icons.Rounded.Wifi, "Geen netwerk", tint = CarroColors.TextMuted.copy(alpha = 0.5f), modifier = Modifier.size(22.dp))
        }
    }
}

// ----------------------------------------------------------------------------- clock + drive

@Composable
private fun ClockDriveCard(state: HomeUiState, actions: HomeActions, onEdit: () -> Unit = {}) {
    CarroCard(Modifier.fillMaxSize().longPress(onEdit)) {
      androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        // Past zich aan de kaartbreedte aan (grote zoom / smalle kaart tijdens navigeren)
        val narrow = maxWidth < 250.dp
        val showDial = maxWidth >= 230.dp
        val pad = if (narrow) 20.dp else 28.dp
        val dialSize = ((maxWidth - pad * 2) * 0.34f).coerceIn(56.dp, 92.dp)
        val clockSize = ((maxWidth - pad * 2).value / 2.6f).coerceIn(48f, 92f).sp
        Column(Modifier.fillMaxSize().padding(pad)) {
            Text("VANDAAG", style = Carro.type.caption, color = CarroColors.RedOnDark)
            Spacer(Modifier.height(10.dp))
            AnimatedContent(
                targetState = state.clock.time,
                transitionSpec = {
                    (slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(420))) togetherWith
                        (slideOutVertically(tween(320)) { -it / 3 } + fadeOut(tween(240)))
                },
                label = "clock",
            ) { t -> Text(t, style = Carro.type.clock.copy(fontSize = clockSize), color = CarroColors.Text, maxLines = 1, softWrap = false) }
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(1.dp).background(CarroColors.Border))
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showDial) {
                    SpeedDial(state.drive.speedKmh, Modifier.size(dialSize))
                    Spacer(Modifier.width(if (narrow) 10.dp else 18.dp))
                }
                Column {
                    if (!state.drive.permission) {
                        Text("Snelheid", style = Carro.type.label, color = CarroColors.TextDim)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "GPS-toegang geven", style = Carro.type.label, color = CarroColors.RedOnDark,
                            modifier = Modifier.pressable { actions.grantLocation() },
                        )
                    } else {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(state.drive.speedKmh?.toString() ?: "–", style = Carro.type.speed, color = CarroColors.Text)
                            Spacer(Modifier.width(6.dp))
                            Text("km/u", style = Carro.type.label, color = CarroColors.TextDim, maxLines = 1, softWrap = false, modifier = Modifier.padding(bottom = 6.dp))
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NearMe, null, tint = CarroColors.RedOnDark, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when {
                                    !state.drive.hasFix -> "GPS zoeken…"
                                    state.drive.compass != null -> "Richting ${state.drive.compass}"
                                    else -> "GPS actief"
                                },
                                style = Carro.type.label, color = CarroColors.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
      }
    }
}

/** Ronde snelheidsboog met animerende rode vulling (0–180 km/u). */
@Composable
internal fun SpeedDial(speed: Int?, modifier: Modifier) {
    val fraction by animateFloatAsState(((speed ?: 0) / 180f).coerceIn(0f, 1f), spring(dampingRatio = 0.8f, stiffness = 60f), label = "speed")
    Canvas(modifier) {
        val stroke = 9.dp.toPx()
        val inset = stroke / 2
        val sweep = 270f
        val start = 135f
        drawArc(
            CarroColors.SurfaceHigher, start, sweep, false,
            topLeft = Offset(inset, inset), size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
        if (fraction > 0.003f) {
            drawArc(
                Brush.sweepGradient(listOf(CarroColors.RedDark, CarroColors.Red, CarroColors.RedLight)), start, sweep * fraction, false,
                topLeft = Offset(inset, inset), size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        // kleine streepjes
        for (i in 0..9) {
            val a = Math.toRadians((start + sweep * i / 9f).toDouble())
            val r1 = size.minDimension / 2 - stroke * 2.1f
            val r2 = r1 - 5.dp.toPx()
            drawLine(
                CarroColors.TextMuted,
                Offset(center.x + (r1 * Math.cos(a)).toFloat(), center.y + (r1 * Math.sin(a)).toFloat()),
                Offset(center.x + (r2 * Math.cos(a)).toFloat(), center.y + (r2 * Math.sin(a)).toFloat()),
                strokeWidth = 1.5.dp.toPx(),
            )
        }
    }
}

// ----------------------------------------------------------------------------- navigation

@Composable
private fun NavigationCard(state: HomeUiState, actions: HomeActions, onEdit: () -> Unit = {}) {
    val nav = state.nav
    if (nav != null) return ActiveNavigation(nav, state, actions, onEdit)
    CarroCard(
        Modifier.fillMaxSize().pressable(
            sound = SoundFx.Kind.OPEN, pressedScale = 0.97f,
            onLongClick = onEdit,
        ) { actions.openNavigation() },
        backdrop = {
            MapArt(Modifier.fillMaxSize())
            // donker verloop onderin zodat tekst leesbaar blijft
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color.Transparent, 1f to Color(0xF20A0A0A)),
                ),
            )
        },
    ) {
        Column(Modifier.fillMaxSize().padding(28.dp)) {
            Text("NAVIGATIE", style = Carro.type.caption, color = CarroColors.RedOnDark)
            Spacer(Modifier.weight(1f))
            Text("Waar gaan we heen?", style = Carro.type.headline, color = Color.White)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
                        .background(CarroColors.redGradient, RoundedCornerShape(CarroShapes.pill))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Navigation, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Start navigatie", style = Carro.type.label, color = Color.White)
                }
                Spacer(Modifier.width(14.dp))
                state.navApp?.let {
                    AppGlyph(it, Icons.Rounded.Navigation, 30.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(it.label, style = Carro.type.label, color = Color(0xFFCFCFCF), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Navigatie bezig: rijdende kaart links, de volgende afslag groot ernaast. */
@Composable
private fun ActiveNavigation(nav: nl.carroautomotive.launcher.nav.NavUi, state: HomeUiState, actions: HomeActions, onEdit: () -> Unit) {
    CarroCard(
        Modifier.fillMaxSize().pressable(
            sound = SoundFx.Kind.OPEN, pressedScale = 0.98f,
            onLongClick = onEdit,
        ) { actions.openNavigation() },
        backdrop = {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    DriveMap(nav.info.maneuver, Modifier.fillMaxSize())
                    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0.7f to Color.Transparent, 1f to Color(0xFF111111))))
                }
                Spacer(Modifier.weight(1.05f))
            }
        },
    ) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                Text("NAVIGATIE", style = Carro.type.caption, color = CarroColors.RedOnDark, modifier = Modifier.padding(22.dp))
            }
            Column(Modifier.weight(1.05f).fillMaxHeight().padding(top = 22.dp, end = 22.dp, bottom = 22.dp, start = 8.dp)) {
                Box(
                    Modifier.size(76.dp).background(CarroColors.redGradient, RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    val icon = nav.icon
                    if (icon != null) {
                        Image(icon, null, colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color.White), modifier = Modifier.size(50.dp))
                    } else {
                        Icon(maneuverIcon(nav.info.maneuver), null, tint = Color.White, modifier = Modifier.size(46.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                AnimatedContent(nav.info.distance, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }, label = "dist") { d ->
                    Text(d.ifBlank { " " }, style = Carro.type.speed.copy(fontSize = 40.sp), color = CarroColors.Text, maxLines = 1)
                }
                Spacer(Modifier.height(6.dp))
                Text(nav.info.instruction, style = Carro.type.title.copy(fontSize = 19.sp, lineHeight = 24.sp), color = CarroColors.Text, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.weight(1f))
                nav.info.eta?.let {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x1AFFFFFF)))
                    Spacer(Modifier.height(10.dp))
                    Text(it, style = Carro.type.label, color = CarroColors.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun maneuverIcon(m: nl.carroautomotive.launcher.nav.Maneuver) = when (m) {
    nl.carroautomotive.launcher.nav.Maneuver.LEFT -> Icons.Rounded.TurnLeft
    nl.carroautomotive.launcher.nav.Maneuver.RIGHT -> Icons.Rounded.TurnRight
    nl.carroautomotive.launcher.nav.Maneuver.ROUNDABOUT -> Icons.Rounded.RoundaboutRight
    nl.carroautomotive.launcher.nav.Maneuver.UTURN -> Icons.Rounded.UTurnLeft
    nl.carroautomotive.launcher.nav.Maneuver.ARRIVE -> Icons.Rounded.Flag
    else -> Icons.Rounded.Straight
}

/** Rijdende nachtkaart: straten schuiven onder je door, de route buigt af zoals de volgende afslag. */
@Composable
private fun DriveMap(maneuver: nl.carroautomotive.launcher.nav.Maneuver, modifier: Modifier) {
    val scroll by ambientFloat(still = 0.35f, from = 0f, to = 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "scroll")
    val dash by ambientFloat(still = 0f, from = 0f, to = -60f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "dash")
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawRect(Brush.radialGradient(listOf(Color(0xFF1C1C1C), Color(0xFF0D0D0D)), center = Offset(w * 0.5f, h * 0.75f), radius = h))
        val block = 56.dp.toPx()
        val off = scroll * block
        val minor = Color(0xFF222222); val major = Color(0xFF2F2F2F)
        rotate(-8f, Offset(w / 2, h / 2)) {
            var x = -w
            while (x < w * 2) { drawLine(minor, Offset(x, -h), Offset(x, h * 2), 2.dp.toPx()); x += block * 0.9f }
            var y = -h + off
            while (y < h * 2) { drawLine(minor, Offset(-w, y), Offset(w * 2, y), 2.dp.toPx()); y += block }
        }
        val cx = w * 0.5f
        val turnY = h * 0.42f
        val end = when (maneuver) {
            nl.carroautomotive.launcher.nav.Maneuver.LEFT, nl.carroautomotive.launcher.nav.Maneuver.UTURN -> Offset(-20f, turnY - h * 0.06f)
            nl.carroautomotive.launcher.nav.Maneuver.RIGHT, nl.carroautomotive.launcher.nav.Maneuver.ROUNDABOUT -> Offset(w + 20f, turnY - h * 0.06f)
            else -> Offset(cx, -20f)
        }
        // de weg waar je op rijdt + de dwarsweg van de afslag
        drawLine(major, Offset(cx, h + 20f), Offset(cx, -20f), 18.dp.toPx())
        if (end.y > 0) drawLine(major, Offset(-20f, turnY - h * 0.06f), Offset(w + 20f, turnY - h * 0.06f), 16.dp.toPx())
        if (maneuver == nl.carroautomotive.launcher.nav.Maneuver.ROUNDABOUT) {
            drawCircle(major, 26.dp.toPx(), Offset(cx, turnY - h * 0.06f), style = Stroke(14.dp.toPx()))
        }
        val route = Path().apply {
            moveTo(cx, h + 20f)
            lineTo(cx, turnY)
            if (end.y > 0) quadraticBezierTo(cx, turnY - h * 0.06f, if (end.x < cx) cx - 40.dp.toPx() else cx + 40.dp.toPx(), turnY - h * 0.06f)
            lineTo(end.x, end.y)
        }
        drawPath(route, CarroColors.RedGlow, style = Stroke(18.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawPath(route, CarroColors.Red, style = Stroke(7.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawPath(route, Color.White.copy(alpha = 0.5f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 40f), dash)))
        // eigen positie: pijl
        val me = Offset(cx, h * 0.82f)
        val s = 16.dp.toPx()
        drawCircle(CarroColors.accent(0.33f), s * 1.9f, me)
        val arrow = Path().apply { moveTo(me.x, me.y - s); lineTo(me.x + s * 0.8f, me.y + s * 0.8f); lineTo(me.x, me.y + s * 0.35f); lineTo(me.x - s * 0.8f, me.y + s * 0.8f); close() }
        drawPath(arrow, Color.White)
    }
}

/** Gestileerde nachtkaart: wegen, een rode route met lopende streep en een pulserende positie. */
@Composable
private fun MapArt(modifier: Modifier) {
    val dash by ambientFloat(still = 0f, from = 0f, to = -60f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "dash")
    val pulse by ambientFloat(still = 0.4f, from = 0f, to = 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "pulse")
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.radialGradient(listOf(Color(0xFF1B1B1B), Color(0xFF0E0E0E)), center = Offset(w * 0.6f, h * 0.35f), radius = w))
        val minor = Color(0xFF232323)
        val major = Color(0xFF2E2E2E)
        // raster van kleine straten
        rotate(-18f, Offset(w / 2, h / 2)) {
            var x = -w
            while (x < w * 2) { drawLine(minor, Offset(x, -h), Offset(x, h * 2), 2.dp.toPx()); x += 46.dp.toPx() }
            var y = -h
            while (y < h * 2) { drawLine(minor, Offset(-w, y), Offset(w * 2, y), 2.dp.toPx()); y += 52.dp.toPx() }
        }
        // hoofdwegen
        val ring = Path().apply {
            moveTo(-20f, h * 0.18f); cubicTo(w * 0.3f, h * 0.05f, w * 0.55f, h * 0.45f, w + 20f, h * 0.30f)
        }
        drawPath(ring, major, style = Stroke(9.dp.toPx(), cap = StrokeCap.Round))
        val a = Path().apply { moveTo(w * 0.15f, h + 20f); cubicTo(w * 0.25f, h * 0.6f, w * 0.45f, h * 0.5f, w * 0.62f, -20f) }
        drawPath(a, major, style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
        // route
        val route = Path().apply {
            moveTo(w * 0.28f, h * 0.70f)
            cubicTo(w * 0.36f, h * 0.52f, w * 0.48f, h * 0.48f, w * 0.56f, h * 0.36f)
            cubicTo(w * 0.62f, h * 0.27f, w * 0.74f, h * 0.24f, w * 0.82f, h * 0.20f)
        }
        drawPath(route, CarroColors.RedGlow, style = Stroke(16.dp.toPx(), cap = StrokeCap.Round))
        drawPath(route, CarroColors.Red, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
        drawPath(
            route, Color.White.copy(alpha = 0.55f),
            style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 50f), dash)),
        )
        // bestemming
        val dest = Offset(w * 0.82f, h * 0.20f)
        drawCircle(Color.White, 7.dp.toPx(), dest)
        drawCircle(CarroColors.Red, 4.dp.toPx(), dest)
        // eigen positie met pulserende ring
        val me = Offset(w * 0.28f, h * 0.70f)
        drawCircle(CarroColors.Red.copy(alpha = (1f - pulse) * 0.45f), 10.dp.toPx() + 26.dp.toPx() * pulse, me)
        drawCircle(Color.White, 11.dp.toPx(), me)
        drawCircle(CarroColors.Red, 7.dp.toPx(), me)
    }
}

// ----------------------------------------------------------------------------- media

@Composable
private fun MediaCard(state: HomeUiState, actions: HomeActions, onEdit: () -> Unit = {}) {
    val np = state.nowPlaying
    CarroCard(
        Modifier.fillMaxSize().longPress(onEdit),
        backdrop = {
            // achtergrond: vervaagde hoes (Android 12+) of Carro-verloop
            if (np?.art != null) {
                Image(
                    np.art, contentDescription = null, contentScale = ContentScale.Crop,
                    alpha = if (nl.carroautomotive.launcher.ui.theme.UiPrefs.perf.blur) 0.45f else 0.22f,
                    modifier = Modifier.fillMaxSize().then(if (nl.carroautomotive.launcher.ui.theme.UiPrefs.perf.blur) Modifier.blur(40.dp) else Modifier),
                )
                // sluier in de themakleur, zodat de (thema-)tekst erop leesbaar blijft in licht én donker
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(CarroColors.Black.copy(alpha = 0.4f), CarroColors.Black.copy(alpha = 0.93f)))))
            } else {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.radialGradient(listOf(CarroColors.accent(0.2f), Color.Transparent), center = Offset(560f, 0f), radius = 700f),
                    ),
                )
            }
        },
    ) {
        Column(Modifier.fillMaxSize().padding(28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("NU SPEELT", style = Carro.type.caption, color = CarroColors.RedOnDark)
                // Bron: CarPlay / Android Auto (via Phone Link) of Bluetooth van de telefoon
                if (np != null && (np.isProjection || np.isBluetooth)) {
                    Spacer(Modifier.width(10.dp))
                    LinkBadge(
                        nl.carroautomotive.launcher.media.MediaSource.label(
                            np.isProjection, np.isBluetooth,
                            state.carPlay.phone?.let { it == PhoneProjection.Phone.IPHONE }, null,
                        ),
                        active = np.isProjection,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (np?.isPlaying == true) Equalizer()
            }
            Spacer(Modifier.height(16.dp))
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f)) {
            val art = (maxWidth * 0.34f).coerceIn(72.dp, 112.dp)
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(art)
                        .background(CarroColors.SurfaceHigher, RoundedCornerShape(18.dp))
                        .pressable(sound = SoundFx.Kind.OPEN, onLongClick = onEdit) { actions.openMusic() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (np?.art != null) {
                        RoundedImage(np.art, RoundedCornerShape(18.dp), Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, tint = CarroColors.TextMuted, modifier = Modifier.size(44.dp))
                    }
                }
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    when {
                        np != null -> {
                            AnimatedContent(np.title to np.artist, transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(200)) }, label = "track") { (title, artist) ->
                                Column {
                                    Text(title.ifBlank { "Onbekend nummer" }, style = Carro.type.title, color = CarroColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(4.dp))
                                    Text(artist, style = Carro.type.body, color = CarroColors.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        !state.mediaAccess -> {
                            Text("Muziek bedienen", style = Carro.type.title, color = CarroColors.Text)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Toegang geven", style = Carro.type.label, color = CarroColors.RedOnDark,
                                modifier = Modifier.pressable { actions.grantMediaAccess() },
                            )
                        }
                        else -> {
                            Text("Niets aan het spelen", style = Carro.type.title, color = CarroColors.Text)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                state.musicApp?.let { "Open ${it.label}" } ?: "Kies een muziek-app",
                                style = Carro.type.body, color = CarroColors.TextDim,
                            )
                        }
                    }
                }
            }
            }
            Spacer(Modifier.height(14.dp))
            ProgressLine(np)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Icons.Rounded.SkipPrevious, "Vorige", 56.dp, primary = false) { actions.previous() }
                AnimatedContent(np?.isPlaying == true, transitionSpec = { scaleIn(tween(220)) + fadeIn() togetherWith scaleOut(tween(160)) + fadeOut() }, label = "pp") { playing ->
                    RoundButton(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pauze" else "Afspelen", 72.dp, primary = true) {
                        if (np == null) actions.openMusic() else actions.playPause()
                    }
                }
                RoundButton(Icons.Rounded.SkipNext, "Volgende", 56.dp, primary = false) { actions.next() }
            }
        }
    }
}

@Composable
private fun ProgressLine(np: NowPlaying?) {
    val now = tickingClock(np?.isPlaying == true, { android.os.SystemClock.elapsedRealtime() }, key = np?.positionMs)
    val fraction = if (np != null && np.durationMs > 0) np.livePosition(now).toFloat() / np.durationMs else 0f
    // Vloeiend glijden alleen waar doorlopende animaties mogen; anders per tik verspringen (geen frame-lus).
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), if (ambientMotion) tween(500, easing = LinearEasing) else snap(), label = "progress")
    Box(Modifier.fillMaxWidth().height(4.dp).background(Color(0x22FFFFFF), RoundedCornerShape(2.dp))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(animated).background(CarroColors.redGradient, RoundedCornerShape(2.dp)))
    }
}

@Composable
private fun Equalizer() {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.height(16.dp)) {
        listOf(520, 380, 640, 450).forEachIndexed { i, d ->
            val h by ambientFloat(still = listOf(0.55f, 0.9f, 0.4f, 0.75f)[i], from = 0.25f, to = 1f, infiniteRepeatable(tween(d, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "eq$i")
            Box(Modifier.width(3.dp).fillMaxHeight(h).background(CarroColors.Red, RoundedCornerShape(2.dp)))
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, size: androidx.compose.ui.unit.Dp, primary: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .then(if (primary) Modifier.drawBehind { drawCircle(CarroColors.RedGlow, radius = this.size.minDimension * 0.62f) } else Modifier)
            .background(if (primary) CarroColors.redGradient else Brush.linearGradient(listOf(CarroColors.SurfaceHigher, CarroColors.SurfaceHigher)), CircleShape)
            .pressable(pressedScale = 0.88f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(size * 0.5f))
    }
}

// ----------------------------------------------------------------------------- dock

@Composable
private fun Dock(state: HomeUiState, actions: HomeActions) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CarPlayTile(state.carPlay, actions, Modifier.weight(2.6f).fillMaxHeight())
        state.dock.forEachIndexed { i, item ->
            CarroCard(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pressable(sound = SoundFx.Kind.OPEN, onLongClick = { actions.editDock(i) }) { actions.openDock(i) },
                radius = CarroShapes.tile,
            ) {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    AppGlyph(item.app, item.fallbackIcon, 44.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        item.app?.label ?: item.title, style = Carro.type.label.copy(fontSize = 14.sp),
                        color = if (item.app != null) CarroColors.Text else CarroColors.TextMuted,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        // vaste Apps-tegel
        Box(
            Modifier
                .width(112.dp)
                .fillMaxHeight()
                .background(CarroColors.redGradient, RoundedCornerShape(CarroShapes.tile))
                .pressable(sound = SoundFx.Kind.OPEN) { actions.openApps() },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Apps, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
                Spacer(Modifier.height(8.dp))
                Text("Alle apps", style = Carro.type.label.copy(fontSize = 14.sp), color = Color.White)
            }
        }
    }
}


// ----------------------------------------------------------------------------- CarPlay

/**
 * Brede tegel voor Apple CarPlay / Android Auto via ZLink, CPLink of een andere ontvanger-app.
 * Ziet een aangesloten telefoon (USB) en laat dat zien met een levende status; tik opent de app,
 * lang indrukken kiest een andere app.
 */
@Composable
private fun CarPlayTile(ui: CarPlayUi, actions: HomeActions, modifier: Modifier) {
    val connected = (ui.phone != null || ui.linked) && !ui.paused
    val pulse by ambientFloat(still = 0.35f, from = 0f, to = 1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "cpPulse")
    val glow by animateFloatAsState(if (connected) 1f else 0f, tween(600), label = "cpGlow")
    val dim by animateFloatAsState(if (ui.paused) 0.55f else 1f, tween(300), label = "cpDim")
    val shape = RoundedCornerShape(CarroShapes.tile)
    Box(
        modifier
            .background(Brush.linearGradient(listOf(Color(0xFF1E1E1E), Color(0xFF121212))), shape)
            .drawBehind {
                // gloed binnen de afgeronde tegel (zonder clip)
                drawRoundRect(
                    Brush.radialGradient(listOf(CarroColors.Red.copy(alpha = 0.10f + 0.28f * glow), Color.Transparent), center = Offset(0f, size.height), radius = size.width * 0.8f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(CarroShapes.tile.toPx()),
                )
            }
            .border(1.dp, if (connected) CarroColors.Red.copy(alpha = 0.55f) else CarroColors.BorderSoft, shape)
            .pressable(sound = SoundFx.Kind.OPEN, pressedScale = 0.97f, onLongClick = { actions.customize(DefaultApps.Role.CARPLAY) }) { actions.openCarPlay() }
            .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).graphicsLayer { alpha = dim }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (connected) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(14.dp)) {
                            Box(Modifier.size(8.dp + 6.dp * pulse).background(CarroColors.Red.copy(alpha = (1f - pulse) * 0.5f), CircleShape))
                            Box(Modifier.size(8.dp).background(CarroColors.Red, CircleShape))
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Phone Link", style = Carro.type.title.copy(fontSize = 20.sp), color = Color.White, maxLines = 1)
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinkBadge("CarPlay", ui.phone == PhoneProjection.Phone.IPHONE && !ui.paused)
                    LinkBadge("Android Auto", ui.phone == PhoneProjection.Phone.ANDROID && !ui.paused)
                }
                Spacer(Modifier.height(6.dp))
                AnimatedContent(Triple(ui.phone, ui.app == null, ui.paused), transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) }, label = "cpStatus") { (phone, noApp, paused) ->
                    Text(
                        when {
                            paused -> "Gepauzeerd · wifi vrij voor internet"
                            noApp -> "Houd ingedrukt om ZLink/CPLink te kiezen"
                            phone == PhoneProjection.Phone.IPHONE -> "iPhone verbonden"
                            phone == PhoneProjection.Phone.ANDROID -> "Telefoon verbonden"
                            ui.linked -> "Telefoon verbonden" + (ui.app?.let { " · ${it.label}" } ?: "")
                            else -> "Tik om te starten" + (ui.app?.let { " · ${it.label}" } ?: "")
                        },
                        style = Carro.type.label.copy(fontSize = 12.sp),
                        color = if ((phone != null || ui.linked) && !paused) CarroColors.RedOnDark else CarroColors.TextDim,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // Pauzeren / hervatten
            Box(
                Modifier.size(46.dp).background(CarroColors.SurfaceHigher, CircleShape)
                    .border(1.5.dp, if (ui.paused) CarroColors.Red else Color.Transparent, CircleShape)
                    .pressable(sound = SoundFx.Kind.TOGGLE) { actions.togglePhoneLink() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (ui.paused) Icons.Rounded.Link else Icons.Rounded.LinkOff,
                    if (ui.paused) "Phone Link hervatten" else "Phone Link pauzeren",
                    tint = if (ui.paused) CarroColors.RedOnDark else CarroColors.TextDim, modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun LinkBadge(label: String, active: Boolean) {
    Box(
        Modifier.background(if (active) CarroColors.Red else Color(0x1FFFFFFF), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) { Text(label, style = Carro.type.label.copy(fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = Color.White, maxLines = 1) }
}
