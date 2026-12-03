package nl.carroautomotive.launcher.ui.setup

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import nl.carroautomotive.launcher.R
import nl.carroautomotive.launcher.sound.SoundFx
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.settings.SettingsActions
import nl.carroautomotive.launcher.ui.settings.SystemState
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors

/**
 * Eerste-start assistent. Elke stap is optioneel: de doorgaan-knop staat altijd vast onderin beeld,
 * ook als een stap op deze unit niet lukt (geen root, geblokkeerd fabrieksmenu, enz.).
 */
@Composable
fun SetupScreen(system: SystemState, actions: SettingsActions, onFinish: () -> Unit) {
    val still = LocalInspectionMode.current
    val logoIn = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) logoIn.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val progress = SetupProgress.of(system)

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.horizontalGradient(listOf(CarroColors.accentShade(0.08f), CarroColors.Black, CarroColors.Black))),
    ) {
        Row(
            Modifier.weight(1f).fillMaxWidth().padding(start = 40.dp, end = 40.dp, top = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(40.dp),
        ) {
            Column(
                Modifier.weight(0.8f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
            ) {
                Image(
                    painterResource(R.drawable.carro_logo), "Carro Automotive",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.width(280.dp).graphicsLayer {
                        alpha = logoIn.value
                        scaleX = 0.92f + 0.08f * logoIn.value
                        scaleY = 0.92f + 0.08f * logoIn.value
                    },
                )
                Spacer(Modifier.height(24.dp))
                Text("Welkom bij je nieuwe headunit", style = Carro.type.headline, color = CarroColors.Text)
                Spacer(Modifier.height(10.dp))
                Text(
                    "Alle stappen zijn optioneel. Lukt iets niet op deze unit? Ga gewoon door — je kunt het later afronden via Instellingen › Installatie-assistent.",
                    style = Carro.type.body, color = CarroColors.TextDim,
                )
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Step(1, "Carro als startscherm", "Druk op Home en je komt altijd bij Carro.", system.isDefaultHome, "Instellen") { actions.makeDefaultHome() }
                Step(2, "GPS-snelheid", "Toon je snelheid en rijrichting op het startscherm.", system.locationGranted, "Toestaan") { actions.grantLocation() }
                Step(3, "Muziekbediening", "Bedien Spotify, YouTube Music, BT-audio en de radio vanaf het startscherm.", system.mediaAccess, "Toestaan") { actions.grantMediaAccess() }
                Step(
                    4, "Oude launcher uitschakelen",
                    when (system.root) {
                        true -> "Root gevonden: Carro schakelt de fabriekslauncher veilig uit."
                        false -> "Geen root: gebruik het PC-installer-script (adb). Je kunt deze stap overslaan."
                        null -> "Controleert of root beschikbaar is…"
                    },
                    system.disabledLaunchers.isNotEmpty(), if (system.root == false) "Root-check" else "Uitschakelen",
                ) { if (system.root == false) actions.checkRoot() else actions.disableOldLaunchers() }
                Step(
                    5, "Carro-opstartlogo",
                    if (system.root == true) "Installeer de geanimeerde Carro-bootanimatie."
                    else "Exporteer het logo en kies het in het fabrieksmenu bij 'Opstartlogo'. Optioneel.",
                    system.bootAnimInstalled, if (system.root == true) "Installeren" else "Exporteren",
                ) { if (system.root == true) actions.installBootAnimation() else actions.exportBootLogo() }
                Spacer(Modifier.height(4.dp))
            }
        }

        // Vaste balk onderin: altijd in beeld, ongeacht schermdichtheid of hoeveel stappen er gelukt zijn.
        Row(
            Modifier.fillMaxWidth().background(CarroColors.Surface).padding(horizontal = 40.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(progress.summary, style = Carro.type.label, color = CarroColors.Text)
                system.busy?.let { Text(it, style = Carro.type.label, color = CarroColors.TextDim) }
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(CarroColors.redGradient)
                    .pressable(sound = SoundFx.Kind.OPEN) { onFinish() }
                    .padding(horizontal = 34.dp, vertical = 16.dp),
            ) { Text(progress.finishLabel, style = Carro.type.label, color = Color.White) }
        }
    }
}

@Composable
private fun Step(n: Int, title: String, text: String, done: Boolean, cta: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(CarroColors.Surface).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(done, transitionSpec = { scaleIn(tween(300)) + fadeIn() togetherWith fadeOut() }, label = "step$n") { ok ->
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(if (ok) CarroColors.Red else CarroColors.SurfaceHigher),
                contentAlignment = Alignment.Center,
            ) {
                if (ok) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(22.dp))
                else Text("$n", style = Carro.type.label, color = CarroColors.TextDim)
            }
        }
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Carro.type.title, color = CarroColors.Text)
            Spacer(Modifier.height(2.dp))
            Text(text, style = Carro.type.label, color = CarroColors.TextDim)
        }
        Spacer(Modifier.width(16.dp))
        if (!done) {
            Box(
                Modifier.clip(RoundedCornerShape(100.dp)).background(CarroColors.SurfaceHigher)
                    .pressable(sound = SoundFx.Kind.OPEN, onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
            ) { Text(cta, style = Carro.type.label, color = CarroColors.Text) }
        }
    }
}
