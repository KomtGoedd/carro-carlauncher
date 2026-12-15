package nl.carroautomotive.launcher.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.carroautomotive.launcher.apps.DefaultApps
import nl.carroautomotive.launcher.core.LauncherSettings
import nl.carroautomotive.launcher.sound.SoundFx
import nl.carroautomotive.launcher.ui.components.LocalFeedback
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors

/** Toestand van de 'installer'-functies, door de ViewModel gevuld. */
@Immutable
data class SystemState(
    val isDefaultHome: Boolean = false,
    val root: Boolean? = null,
    val oldLaunchers: List<String> = emptyList(),
    val keptLaunchers: List<String> = emptyList(),
    val disabledLaunchers: List<String> = emptyList(),
    val bootAnimInstalled: Boolean = false,
    val locationGranted: Boolean = false,
    val mediaAccess: Boolean = false,
    val busy: String? = null,
    val deviceInfo: String = "",
    val version: String = "",
    val overlayAllowed: Boolean = false,
)

interface SettingsActions {
    fun close()
    fun pickRoleApp(role: DefaultApps.Role)
    fun setSound(on: Boolean)
    fun setVolume(v: Float)
    fun setHaptics(on: Boolean)
    fun setImmersive(on: Boolean)
    fun makeDefaultHome()
    fun disableOldLaunchers()
    fun restoreOldLaunchers()
    fun installBootAnimation()
    fun restoreBootAnimation()
    fun exportBootLogo()
    fun grantLocation()
    fun grantMediaAccess()
    fun checkRoot()
    fun runSetupAgain()
    fun pickDock(index: Int)
    fun setCarPlayAutoLaunch(on: Boolean)
    fun setAutoResume(on: Boolean) {}
    fun setZoom(zoom: Float) {}
    fun editWidget(slot: Int) {}
    fun allowOverlay() {}
    fun setTheme(id: String) {}
    fun setLight(on: Boolean) {}
    fun setPerf(id: String) {}
    fun setBtAudioKeepAlive(on: Boolean) {}
    fun setCarroRingtone(on: Boolean) {}
    fun setCallSounds(on: Boolean) {}
    fun openDevSettings()
    fun checkUpdate() {}
    fun installUpdate() {}
}

@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    system: SystemState,
    roleLabels: Map<DefaultApps.Role, String>,
    actions: SettingsActions,
    dockTiles: List<Pair<String, String?>> = emptyList(),
    update: nl.carroautomotive.launcher.update.UpdateState = nl.carroautomotive.launcher.update.UpdateState.Idle,
) {
    Column(Modifier.fillMaxSize().background(CarroColors.Black)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(56.dp).clip(CircleShape).background(CarroColors.SurfaceHigh).pressable(sound = SoundFx.Kind.BACK) { actions.close() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.ArrowBack, "Terug", tint = CarroColors.Text, modifier = Modifier.size(28.dp)) }
            Spacer(Modifier.width(20.dp))
            Column {
                Text("CARRO LAUNCHER", style = Carro.type.caption, color = CarroColors.RedOnDark)
                Text("Instellingen", style = Carro.type.headline, color = CarroColors.Text)
            }
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(system.busy != null, enter = fadeIn(), exit = fadeOut()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = CarroColors.Red, strokeWidth = 3.dp, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(system.busy.orEmpty(), style = Carro.type.label, color = CarroColors.TextDim)
                }
            }
        }
        Row(
            Modifier.fillMaxSize().padding(horizontal = 28.dp).padding(bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                Section("Weergave") { DisplaySettings(actions) }
                Section("Startscherm indelen") {
                    InfoText("Tip: houd een kaart op het startscherm ingedrukt om een andere widget te kiezen, of een tegel om er een andere app op te zetten.")
                    nl.carroautomotive.launcher.ui.home.WidgetLayout.parse(settings.widgets).forEachIndexed { i, w ->
                        NavRow("Widget ${i + 1}", w.title) { actions.editWidget(i) }
                    }
                    NavRow("CarPlay / Android Auto", roleLabels[DefaultApps.Role.CARPLAY] ?: "Niet gekozen") { actions.pickRoleApp(DefaultApps.Role.CARPLAY) }
                    ToggleRow("CarPlay automatisch openen", "Start de CarPlay-app zodra een telefoon via USB wordt aangesloten", settings.carPlayAutoLaunch) { actions.setCarPlayAutoLaunch(it) }
                    NavRow("Navigatie", roleLabels[DefaultApps.Role.NAVIGATION] ?: "Niet gekozen") { actions.pickRoleApp(DefaultApps.Role.NAVIGATION) }
                    NavRow("Muziek", roleLabels[DefaultApps.Role.MUSIC] ?: "Niet gekozen") { actions.pickRoleApp(DefaultApps.Role.MUSIC) }
                    ToggleRow("Muziek automatisch verder afspelen", "Bij starten van de auto speelt je muziek (ook via Bluetooth) vanzelf verder, tenzij je zelf op pauze drukte", settings.autoResume) { actions.setAutoResume(it) }
                    ToggleRow("Bluetooth-muziek altijd hoorbaar", "Houdt de audio-uitgang open zolang er muziek van je telefoon speelt (nodig op Junsun)", settings.btAudioKeepAlive) { actions.setBtAudioKeepAlive(it) }
                    NavRow("Telefoon", roleLabels[DefaultApps.Role.PHONE] ?: "Niet gekozen") { actions.pickRoleApp(DefaultApps.Role.PHONE) }
                    dockTiles.forEachIndexed { i, (title, app) ->
                        NavRow("Tegel ${i + 1} · $title", app ?: "Leeg") { actions.pickDock(i) }
                    }
                }
                Section("Geluid & gevoel") {
                    ToggleRow("Touch-geluiden", "Zachte Carro-tikjes bij elke aanraking", settings.soundEnabled) { actions.setSound(it) }
                    AnimatedVisibility(settings.soundEnabled, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                        Row(Modifier.padding(horizontal = 22.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Volume", style = Carro.type.label, color = CarroColors.TextDim, modifier = Modifier.width(90.dp))
                            val fb = LocalFeedback.current
                            Slider(
                                value = settings.soundVolume, onValueChange = { actions.setVolume(it) },
                                onValueChangeFinished = { fb.play(SoundFx.Kind.TAP) },
                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = CarroColors.Red, inactiveTrackColor = CarroColors.SurfaceHigher),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    ToggleRow("Trillen", "Korte haptische tik (als het scherm dat ondersteunt)", settings.hapticsEnabled) { actions.setHaptics(it) }
                    ToggleRow("Carro-beltoon", "Eigen beltoon bij inkomende gesprekken; uit zet je vorige beltoon terug", settings.carroRingtone) { actions.setCarroRingtone(it) }
                    ToggleRow("Belgeluiden", "Zacht geluid bij verbinden en ophangen", settings.callSounds) { actions.setCallSounds(it) }
                }
                Section("Weergave") {
                    ToggleRow("Volledig scherm", "Verberg de systeembalken van de headunit", settings.immersive) { actions.setImmersive(it) }
                }
                Section("Machtigingen") {
                    StatusRow("GPS-snelheid", system.locationGranted, if (system.locationGranted) "Toegestaan" else "Toestaan") { actions.grantLocation() }
                    StatusRow("Muziekbediening", system.mediaAccess, if (system.mediaAccess) "Toegestaan" else "Toestaan") { actions.grantMediaAccess() }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                Section("Startscherm") {
                    StatusRow("Carro is standaard-startscherm", system.isDefaultHome, if (system.isDefaultHome) "Actief" else "Instellen") { actions.makeDefaultHome() }
                    StatusRow("Belscherm boven alles", system.overlayAllowed, if (system.overlayAllowed) "Actief" else "Toestaan") { actions.allowOverlay() }
                    InfoText("Oude launcher uitschakelen, bootanimatie en andere root-functies staan in Dev Settings › Root & systeem.")
                }
                Section("Opstartlogo") {
                    InfoText("Bij een volledige herstart verschijnt het Carro-logo. Terugkomen uit standby (contact aan) blijft razendsnel, zonder logo.")
                    ActionRow("Opstartlogo instellen (zonder root)", "Maakt het logo voor dit scherm en helpt je het in het fabrieksmenu te kiezen") { actions.exportBootLogo() }
                }
                Section("Updates") { UpdateRow(update, system.version, actions) }
                Section("Over") {
                    InfoText("Carro Launcher ${system.version}\n${system.deviceInfo}")
                    ActionRow("Installatie-assistent opnieuw", null) { actions.runSetupAgain() }
                    ActionRow("Dev Settings", "Probleemoplossers en service (pincode)") { actions.openDevSettings() }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(title.uppercase(), style = Carro.type.caption, color = CarroColors.TextMuted, modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 10.dp))
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(CarroColors.Surface).padding(vertical = 6.dp),
        content = content,
    )
}

@Composable
private fun NavRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(64.dp).pressable(pressedScale = 0.98f, sound = SoundFx.Kind.OPEN, onClick = onClick).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = Carro.type.body, color = CarroColors.Text, modifier = Modifier.weight(1f))
        Text(value, style = Carro.type.label, color = CarroColors.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(Icons.Rounded.ChevronRight, null, tint = CarroColors.TextMuted)
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(pressedScale = 0.98f, sound = SoundFx.Kind.TOGGLE) { onChange(!checked) }.padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Carro.type.body, color = CarroColors.Text)
            Text(subtitle, style = Carro.type.label, color = CarroColors.TextMuted)
        }
        CarroSwitch(checked)
    }
}

/** Zoom (groter/kleiner) en kleurthema; werkt direct in alle Carro-schermen. */
@Composable
private fun DisplaySettings(actions: SettingsActions) {
    val zoom = nl.carroautomotive.launcher.ui.theme.UiPrefs.zoom
    val palette = nl.carroautomotive.launcher.ui.theme.UiPrefs.palette
    Column(Modifier.padding(horizontal = 22.dp, vertical = 14.dp)) {
        Text("Grootte", style = Carro.type.body, color = CarroColors.Text)
        Text("Alles groter of kleiner, tekst en iconen blijven scherp", style = Carro.type.label, color = CarroColors.TextMuted)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            nl.carroautomotive.launcher.ui.theme.Zoom.steps.forEach { z ->
                val sel = kotlin.math.abs(zoom - z.factor) < 0.01f
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(if (sel) CarroColors.redGradient else Brush.linearGradient(listOf(CarroColors.SurfaceHigher, CarroColors.SurfaceHigher)))
                        .pressable(sound = SoundFx.Kind.TOGGLE) { actions.setZoom(z.factor) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(z.label, style = Carro.type.label.copy(fontSize = (13 + (z.factor - 1f) * 14).sp), color = if (sel) Color.White else CarroColors.TextDim, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Kleurthema", style = Carro.type.body, color = CarroColors.Text)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            nl.carroautomotive.launcher.ui.theme.Palettes.all.forEach { p ->
                val sel = p.id == palette.id
                Column(
                    Modifier.weight(1f).pressable(sound = SoundFx.Kind.TOGGLE) { actions.setTheme(p.id) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(p.light), Color(p.accent), Color(p.dark))))
                            .then(if (sel) Modifier.border(3.dp, Color.White, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) { if (sel) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                    Spacer(Modifier.height(6.dp))
                    Text(p.name, style = Carro.type.label.copy(fontSize = 12.sp), color = if (sel) CarroColors.Text else CarroColors.TextMuted, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Lichte achtergrond", style = Carro.type.body, color = CarroColors.Text)
                Text("Licht thema i.p.v. donker (overdag beter leesbaar)", style = Carro.type.label, color = CarroColors.TextMuted)
            }
            Box(Modifier.pressable(sound = SoundFx.Kind.TOGGLE) { actions.setLight(!nl.carroautomotive.launcher.ui.theme.UiPrefs.light) }) {
                CarroSwitch(nl.carroautomotive.launcher.ui.theme.UiPrefs.light)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Prestaties", style = Carro.type.body, color = CarroColors.Text)
        Text("Op tragere schermen (minder animaties) voelt het vloeiender", style = Carro.type.label, color = CarroColors.TextMuted)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            nl.carroautomotive.launcher.ui.theme.Perf.entries.forEach { pf ->
                val sel = pf == nl.carroautomotive.launcher.ui.theme.UiPrefs.perf
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(if (sel) CarroColors.redGradient else Brush.linearGradient(listOf(CarroColors.SurfaceHigher, CarroColors.SurfaceHigher)))
                        .pressable(sound = SoundFx.Kind.TOGGLE) { actions.setPerf(pf.name) }.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(pf.label, style = Carro.type.label, color = if (sel) Color.White else CarroColors.TextDim, maxLines = 1) }
            }
        }
    }
}

/** Eigen schakelaar: veert met een spring en kleurt naar Carro-rood. */
@Composable
fun CarroSwitch(checked: Boolean) {
    val x by animateDpAsState(if (checked) 26.dp else 0.dp, spring(dampingRatio = 0.6f, stiffness = 500f), label = "switch")
    val track by animateColorAsState(if (checked) CarroColors.Red else CarroColors.SurfaceHigher, label = "track")
    Box(Modifier.size(58.dp, 32.dp).clip(RoundedCornerShape(16.dp)).background(track).padding(3.dp)) {
        Box(Modifier.offset(x = x).size(26.dp).clip(CircleShape).background(Color.White))
    }
}

@Composable
private fun StatusRow(title: String, ok: Boolean, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(64.dp).pressable(pressedScale = 0.98f, enabled = !ok, onClick = onClick).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline, null,
            tint = if (ok) CarroColors.Success else CarroColors.Warning, modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(14.dp))
        Text(title, style = Carro.type.body, color = CarroColors.Text, modifier = Modifier.weight(1f))
        Text(value, style = Carro.type.label, color = if (ok) CarroColors.TextDim else CarroColors.RedOnDark)
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String?, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(pressedScale = 0.98f, enabled = enabled, sound = SoundFx.Kind.OPEN, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Carro.type.body, color = if (enabled) CarroColors.Text else CarroColors.TextMuted)
            subtitle?.let { Text(it, style = Carro.type.label, color = CarroColors.TextMuted) }
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = CarroColors.TextMuted)
    }
}

@Composable
private fun UpdateRow(u: nl.carroautomotive.launcher.update.UpdateState, version: String, actions: SettingsActions) {
    val (title, sub, onClick) = when (u) {
        is nl.carroautomotive.launcher.update.UpdateState.Available ->
            Triple("Update naar ${u.manifest.versionName} installeren", (if (u.source.isNotBlank()) "Gevonden via ${u.source} · " else "") + u.manifest.notes.ifBlank { "Nieuwe versie beschikbaar" }.lines().first(), actions::installUpdate)
        is nl.carroautomotive.launcher.update.UpdateState.Downloading ->
            Triple("Downloaden… ${(u.progress * 100).toInt()}%", "Versie ${u.manifest.versionName}", null)
        is nl.carroautomotive.launcher.update.UpdateState.Installing ->
            Triple("Installeren…", "Carro herstart zo meteen", null)
        nl.carroautomotive.launcher.update.UpdateState.Checking -> Triple("Controleren…", "Zoekt via wifi naar je pc, daarna via internet", null)
        is nl.carroautomotive.launcher.update.UpdateState.UpToDate -> Triple("Carro is up-to-date", "Versie $version · tik om opnieuw te controleren", actions::checkUpdate)
        is nl.carroautomotive.launcher.update.UpdateState.Failed -> Triple("Controleren op updates", u.message, actions::checkUpdate)
        nl.carroautomotive.launcher.update.UpdateState.Idle -> Triple("Controleren op updates", "Versie $version · via wifi (pc) en internet", actions::checkUpdate)
    }
    ActionRow(title, sub, enabled = onClick != null) { onClick?.invoke() }
}

@Composable
private fun InfoText(text: String) {
    Row(Modifier.padding(horizontal = 22.dp, vertical = 10.dp)) {
        Icon(Icons.Rounded.Info, null, tint = CarroColors.TextMuted, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = Carro.type.label, color = CarroColors.TextDim)
    }
}
