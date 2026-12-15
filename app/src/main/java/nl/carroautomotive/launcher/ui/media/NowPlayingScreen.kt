package nl.carroautomotive.launcher.ui.media

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import nl.carroautomotive.launcher.media.NowPlaying
import nl.carroautomotive.launcher.sound.SoundFx
import androidx.compose.animation.core.snap
import nl.carroautomotive.launcher.ui.components.ambientMotion
import nl.carroautomotive.launcher.ui.components.RoundedImage
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.components.tickingClock
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors

interface NowPlayingActions {
    fun close()
    fun playPause()
    fun next()
    fun previous()
    fun seekTo(ms: Long)
    fun openSource()
}

/** Groot 'Nu speelt'-scherm: grote hoes, grote knoppen, ook voor Bluetooth-audio van de telefoon. */
@Composable
fun NowPlayingScreen(np: NowPlaying?, sourceLabel: String, actions: NowPlayingActions) {
    Box(Modifier.fillMaxSize().background(CarroColors.Black)) {
        if (np?.art != null) {
            Image(np.art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().then(if (nl.carroautomotive.launcher.ui.theme.UiPrefs.perf.blur) Modifier.blur(60.dp) else Modifier).alpha(if (nl.carroautomotive.launcher.ui.theme.UiPrefs.perf.blur) 0.55f else 0.25f))
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(CarroColors.Black.copy(alpha = 0.6f), CarroColors.Black.copy(alpha = 0.9f)))))
        } else {
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(CarroColors.accent(0.27f), Color.Transparent), center = Offset(300f, 200f), radius = 1100f)))
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 28.dp)) {
            // ---------------- kop
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(56.dp).background(CarroColors.Text.copy(alpha = 0.13f), CircleShape).pressable(sound = SoundFx.Kind.BACK) { actions.close() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Terug", tint = CarroColors.Text) }
                Spacer(Modifier.width(18.dp))
                Text("NU SPEELT", style = Carro.type.caption, color = CarroColors.RedOnDark)
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.background(CarroColors.Text.copy(alpha = 0.13f), RoundedCornerShape(100.dp)).pressable(sound = SoundFx.Kind.OPEN) { actions.openSource() }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(when { np?.isProjection == true -> Icons.Rounded.PhoneIphone; np?.isBluetooth == true -> Icons.Rounded.Bluetooth; else -> Icons.AutoMirrored.Rounded.OpenInNew }, null, tint = CarroColors.Text, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(sourceLabel, style = Carro.type.label, color = CarroColors.Text, maxLines = 1)
                }
            }
            // ---------------- hoes + info
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(420.dp).then(if (nl.carroautomotive.launcher.ui.theme.UiPrefs.perf.decorative) Modifier.shadow(40.dp, RoundedCornerShape(32.dp), clip = false, ambientColor = CarroColors.Red, spotColor = Color.Black) else Modifier)
                        .background(Brush.linearGradient(listOf(CarroColors.SurfaceHigher, CarroColors.Surface)), RoundedCornerShape(32.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(np?.art, transitionSpec = { fadeIn(tween(500)) togetherWith fadeOut(tween(300)) }, label = "art") { art ->
                        if (art != null) RoundedImage(art, RoundedCornerShape(32.dp), Modifier.fillMaxSize(), contentDescription = np?.title)
                        else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.MusicNote, null, tint = CarroColors.TextMuted, modifier = Modifier.size(150.dp))
                        }
                    }
                }
                Spacer(Modifier.width(56.dp))
                Column(Modifier.weight(1f)) {
                    AnimatedContent(np?.title to np?.artist, transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(200)) }, label = "t") { (t, a) ->
                        Column {
                            Text(
                                t?.ifBlank { null } ?: "Niets aan het spelen",
                                style = Carro.type.headline.copy(fontSize = 46.sp, lineHeight = 52.sp), color = CarroColors.Text,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(a.orEmpty(), style = Carro.type.title.copy(fontSize = 26.sp), color = CarroColors.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (!np?.album.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(np!!.album, style = Carro.type.body, color = CarroColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Spacer(Modifier.height(40.dp))
                    Progress(np, actions)
                    Spacer(Modifier.height(36.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(36.dp)) {
                        Round(Icons.Rounded.SkipPrevious, "Vorige", 88.dp, false) { actions.previous() }
                        AnimatedContent(np?.isPlaying == true, transitionSpec = { scaleIn(tween(220)) + fadeIn() togetherWith scaleOut(tween(160)) + fadeOut() }, label = "pp") { playing ->
                            Round(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pauze" else "Afspelen", 118.dp, true) { actions.playPause() }
                        }
                        Round(Icons.Rounded.SkipNext, "Volgende", 88.dp, false) { actions.next() }
                    }
                }
            }
        }
    }
}

@Composable
private fun Progress(np: NowPlaying?, actions: NowPlayingActions) {
    // De tijd loopt altijd door; alleen in de zuinige standen één tik per seconde en zonder glij-animatie.
    val now = tickingClock(np?.isPlaying == true, { android.os.SystemClock.elapsedRealtime() }, key = np?.positionMs)
    val dur = np?.durationMs ?: 0L
    val pos = np?.livePosition(now) ?: 0L
    val f by animateFloatAsState(
        if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f,
        if (ambientMotion) tween(500, easing = LinearEasing) else snap(), label = "p",
    )
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(28.dp).pointerInput(dur) {
            detectTapGestures { o -> if (dur > 0) actions.seekTo((o.x / size.width * dur).toLong()) }
        },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(6.dp).background(CarroColors.Text.copy(alpha = 0.15f), RoundedCornerShape(3.dp))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(f).background(CarroColors.redGradient, RoundedCornerShape(3.dp)))
        }
    }
    if (dur > 0) {
        Row(Modifier.fillMaxWidth()) {
            Text(time(pos), style = Carro.type.label, color = CarroColors.TextDim)
            Spacer(Modifier.weight(1f))
            Text("-" + time((dur - pos).coerceAtLeast(0)), style = Carro.type.label, color = CarroColors.TextDim)
        }
    }
}

private fun time(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }

@Composable
private fun Round(icon: ImageVector, label: String, size: Dp, primary: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(size).background(if (primary) CarroColors.redGradient else Brush.linearGradient(listOf(CarroColors.Text.copy(alpha = 0.15f), CarroColors.Text.copy(alpha = 0.08f))), CircleShape)
            .pressable(sound = SoundFx.Kind.TAP, pressedScale = 0.9f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = if (primary) Color.White else CarroColors.Text, modifier = Modifier.size(size * 0.46f)) }
}
