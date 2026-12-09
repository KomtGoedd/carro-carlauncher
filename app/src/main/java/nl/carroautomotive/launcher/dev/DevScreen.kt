package nl.carroautomotive.launcher.dev

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import nl.carroautomotive.launcher.sound.SoundFx
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.settings.CarroSwitch
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors

enum class DevSection(val title: String, val icon: ImageVector) {
    TROUBLESHOOT("Probleemoplossers", Icons.Rounded.Build),
    DEVELOPER("Ontwikkelaar", Icons.Rounded.Code),
    SYSTEM("Systeem", Icons.Rounded.Info),
    LAYOUT("Launcher", Icons.Rounded.Dashboard),
    APPS("Apps", Icons.Rounded.Apps),
    TERMINAL("Terminal", Icons.Rounded.Terminal),
    ROOT("Root & systeem", Icons.Rounded.AdminPanelSettings),
    SECURITY("Beveiliging", Icons.Rounded.Lock),
}

interface DevActions {
    fun close()
    fun runChecks()
    fun fix(id: String)
    fun fixAll()
    fun setUsbDebugging(on: Boolean)
    fun setWifiAdb(on: Boolean)
    fun setStayAwake(on: Boolean)
    fun setShowTouches(on: Boolean)
    fun setPointerLocation(on: Boolean)
    fun setAnimationScale(scale: Float)
    fun openAndroidDeveloperOptions()
    fun openAndroidSettings()
    fun openCarSettings()
    fun exportDiagnostics()
    fun exportSystem() {}
    fun exportInfo() {}
    fun openBridge() {}
    fun checkRoot() {}
    fun disableOldLaunchers() {}
    fun restoreOldLaunchers() {}
    fun installBootAnimation() {}
    fun restoreBootAnimation() {}
    fun setVendorCallUi(disabled: Boolean) {}
    fun setPodofoMode(on: Boolean) {}
    fun resetToDefaults() {}
    fun loadApps() {}
    fun setAppHidden(pkg: String, hidden: Boolean) {}
    fun setAppEnabled(pkg: String, enabled: Boolean) {}
    fun runCommand(cmd: String) {}
    fun clearTerminal() {}
    fun showDiagnostics() {}
    fun reboot()
    fun rebootRecovery()
    fun restartLauncher()
    fun resetLayout()
    fun rerunSetup()
    fun refreshIcons()
    fun changePin()
    fun lockNow()
}

@Composable
fun DevScreen(
    section: DevSection,
    onSection: (DevSection) -> Unit,
    results: List<CheckResult>,
    running: String?,
    toggles: DevToggles,
    caps: DevCapabilities,
    info: List<Pair<String, String>>,
    isDefaultPin: Boolean,
    actions: DevActions,
    root: RootState = RootState(),
    apps: List<DevViewModel.AppItem> = emptyList(),
    terminal: String = "",
    hasRoot: Boolean = false,
    podofoMode: Boolean = false,
) {
    Row(Modifier.fillMaxSize().background(CarroColors.Black)) {
        // ---------------- navigatie
        Column(Modifier.width(280.dp).fillMaxHeight().background(CarroColors.Surface).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(CarroColors.SurfaceHigher).pressable(sound = SoundFx.Kind.BACK) { actions.close() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.ArrowBack, "Sluiten", tint = CarroColors.Text) }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("CARRO", style = Carro.type.caption, color = CarroColors.RedOnDark)
                    Text("Dev Settings", style = Carro.type.title, color = CarroColors.Text)
                }
            }
            Spacer(Modifier.height(28.dp))
            val idx = DevSection.entries.indexOf(section)
            val y by animateDpAsState(60.dp * idx, spring(dampingRatio = 0.75f, stiffness = 420f), label = "devnav")
            Box {
                Box(Modifier.offset(y = y).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp)).background(CarroColors.redGradient))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DevSection.entries.forEach { s ->
                        Row(
                            Modifier.fillMaxWidth().height(52.dp).pressable(pressedScale = 0.97f) { onSection(s) }.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(s.icon, null, tint = if (s == section) Color.White else CarroColors.TextDim, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(14.dp))
                            Text(s.title, style = Carro.type.label, color = if (s == section) Color.White else CarroColors.TextDim)
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(running != null, enter = fadeIn(), exit = fadeOut()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = CarroColors.Red, strokeWidth = 3.dp, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(running.orEmpty(), style = Carro.type.label, color = CarroColors.TextDim)
                }
            }
        }
        // ---------------- inhoud
        AnimatedContent(
            section,
            transitionSpec = { (fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 12 }) togetherWith fadeOut(tween(120)) },
            label = "devsection",
            modifier = Modifier.weight(1f).fillMaxHeight(),
        ) { s ->
            Column(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp)) {
                when (s) {
                    DevSection.TROUBLESHOOT -> Troubleshoot(results, running != null, actions)
                    DevSection.DEVELOPER -> Developer(toggles, caps, actions)
                    DevSection.SYSTEM -> SystemInfo(info, actions)
                    DevSection.LAYOUT -> Layout(actions)
                    DevSection.SECURITY -> Security(isDefaultPin, actions)
                    DevSection.APPS -> AppsSection(apps, hasRoot, actions)
                    DevSection.TERMINAL -> TerminalSection(terminal, actions)
                    DevSection.ROOT -> RootSection(root, podofoMode, actions)
                }
            }
        }
    }
}

// ------------------------------------------------------------------------- probleemoplossers

@Composable
private fun ColumnScope.Troubleshoot(results: List<CheckResult>, busy: Boolean, actions: DevActions) {
    val problems = results.count { it.diagnosis.status in setOf(Check.Status.FAIL, Check.Status.ERROR, Check.Status.WARN) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Automatische probleemoplossers", style = Carro.type.headline, color = CarroColors.Text)
            Text(
                when {
                    results.isEmpty() -> "Controleer de headunit op de bekende problemen en los ze met één tik op."
                    problems == 0 -> "Alles in orde — ${results.size} controles geslaagd."
                    else -> "$problems ${if (problems == 1) "aandachtspunt" else "aandachtspunten"} gevonden."
                },
                style = Carro.type.body, color = if (problems > 0) CarroColors.RedOnDark else CarroColors.TextDim,
            )
        }
        Pill("Opnieuw controleren", primary = false, enabled = !busy) { actions.runChecks() }
        Spacer(Modifier.width(12.dp))
        Pill("Alles oplossen", primary = true, enabled = !busy && problems > 0) { actions.fixAll() }
    }
    Spacer(Modifier.height(18.dp))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
        items(results, key = { it.id }) { r -> CheckRow(r, busy) { actions.fix(r.id) } }
    }
}

@Composable
private fun CheckRow(r: CheckResult, busy: Boolean, onFix: () -> Unit) {
    val (icon, tint) = when (r.diagnosis.status) {
        Check.Status.OK -> Icons.Rounded.CheckCircle to CarroColors.Success
        Check.Status.WARN -> Icons.Rounded.Warning to CarroColors.Warning
        Check.Status.FAIL, Check.Status.ERROR -> Icons.Rounded.Cancel to CarroColors.RedOnDark
        Check.Status.SKIPPED -> Icons.Rounded.RemoveCircleOutline to CarroColors.TextMuted
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CarroColors.Surface).animateContentSize().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(icon, label = "status") { i -> Icon(i, null, tint = tint, modifier = Modifier.size(28.dp)) }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(r.title, style = Carro.type.body.copy(fontFamily = Carro.type.title.fontFamily), color = CarroColors.Text)
            Text(r.diagnosis.detail, style = Carro.type.label, color = CarroColors.TextDim)
        }
        if (r.diagnosis.fixable && r.diagnosis.status != Check.Status.OK) {
            Spacer(Modifier.width(12.dp))
            Pill("Oplossen", primary = true, enabled = !busy, onClick = onFix)
        }
    }
}

// ------------------------------------------------------------------------- ontwikkelaar

@Composable
private fun ColumnScope.Developer(t: DevToggles, caps: DevCapabilities, actions: DevActions) {
    Text("Ontwikkelaarsopties", style = Carro.type.headline, color = CarroColors.Text)
    Text(
        if (caps.secureSettings || caps.root == true) "Wijzigingen worden direct toegepast."
        else "Alleen-lezen: installeer via het PC-script (geeft systeemrechten) of gebruik root om te wijzigen.",
        style = Carro.type.body, color = if (caps.secureSettings || caps.root == true) CarroColors.TextDim else CarroColors.Warning,
    )
    Spacer(Modifier.height(16.dp))
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card {
            Toggle("USB-foutopsporing", "adb via de USB-poort", t.usbDebugging) { actions.setUsbDebugging(it) }
            Toggle("ADB via wifi", "Poort 5555 — handig zonder kabel in de auto (root)", t.wifiAdb) { actions.setWifiAdb(it) }
            Toggle("Scherm aan houden", "Niet dimmen terwijl de unit stroom heeft", t.stayAwake) { actions.setStayAwake(it) }
            Toggle("Aanrakingen tonen", "Visuele stip bij elke aanraking (voor demo's/opnames)", t.showTouches) { actions.setShowTouches(it) }
            Toggle("Aanwijzerlocatie", "Coördinaten en sporen — test de touchscreen-kalibratie", t.pointerLocation) { actions.setPointerLocation(it) }
        }
        Card {
            Column(Modifier.padding(horizontal = 22.dp, vertical = 14.dp)) {
                Text("Animatiesnelheid", style = Carro.type.body, color = CarroColors.Text)
                Text("Voor het hele systeem. Carro-animaties schalen mee.", style = Carro.type.label, color = CarroColors.TextMuted)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(0f to "Uit", 0.5f to "0,5×", 1f to "1×", 1.5f to "1,5×").forEach { (v, l) ->
                        Pill(l, primary = t.animationScale == v, enabled = true, modifier = Modifier.weight(1f)) { actions.setAnimationScale(v) }
                    }
                }
            }
        }
        Card {
            Link("Android-ontwikkelaarsopties openen") { actions.openAndroidDeveloperOptions() }
            Link("Android-instellingen openen") { actions.openAndroidSettings() }
            Link("Auto-/fabrieksinstellingen openen") { actions.openCarSettings() }
        }
    }
}

// ------------------------------------------------------------------------- systeem

@Composable
private fun ColumnScope.SystemInfo(info: List<Pair<String, String>>, actions: DevActions) {
    Text("Systeem", style = Carro.type.headline, color = CarroColors.Text)
    Spacer(Modifier.height(16.dp))
    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(Modifier.weight(1.3f).fillMaxHeight().verticalScroll(rememberScrollState())) {
            info.forEach { (k, v) ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp)) {
                    Text(k, style = Carro.type.label, color = CarroColors.TextMuted, modifier = Modifier.width(150.dp))
                    Text(v, style = Carro.type.label, color = CarroColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Card(Modifier.weight(1f)) {
            Link("Diagnose tonen (voor Claude)", "Maak een foto van elke pagina en stuur ze op · zonder contacten of nummers") { actions.showDiagnostics() }
            Link("Info exporteren (klein, voor Claude)", "Alleen tekst: props, pakketten, partities, logs — komt altijd door bij uploaden") { actions.exportInfo() }
            Link("Systeem + apps exporteren (groot)", "Ook de launcher + vendor-apps; kan te groot zijn om te uploaden") { actions.exportSystem() }
            Link("Diagnoserapport exporteren", "Info + controles + log → Download/Carro") { actions.exportDiagnostics() }
            Link("Launcher herstarten", "Carro opnieuw laden") { actions.restartLauncher() }
            Link("Carro Bridge (pc-dashboard)", "Bedien/test de tablet vanaf je pc-browser via wifi") { actions.openBridge() }
            Link("Headunit herstarten", "Volledige herstart (root)") { actions.reboot() }
            Link("Herstart naar recovery", "Alleen voor service (root)") { actions.rebootRecovery() }
        }
    }
}

// ------------------------------------------------------------------------- launcher

@Composable
private fun ColumnScope.Layout(actions: DevActions) {
    Text("Launcher", style = Carro.type.headline, color = CarroColors.Text)
    Text("De indeling van het startscherm pas je aan door een tegel lang in te drukken, of via Instellingen › Startscherm indelen.", style = Carro.type.body, color = CarroColors.TextDim)
    Spacer(Modifier.height(16.dp))
    Card {
        Link("Indeling terugzetten", "Alle tegels en standaard-apps opnieuw automatisch kiezen") { actions.resetLayout() }
        Link("App-lijst en iconen verversen", null) { actions.refreshIcons() }
        Link("Installatie-assistent opnieuw tonen", null) { actions.rerunSetup() }
    }
}

// ------------------------------------------------------------------------- apps

@Composable
private fun ColumnScope.AppsSection(apps: List<DevViewModel.AppItem>, hasRoot: Boolean, actions: DevActions) {
    androidx.compose.runtime.LaunchedEffect(Unit) { actions.loadApps() }
    Text("Apps", style = Carro.type.headline, color = CarroColors.Text)
    Text("Verberg apps uit de app-lade. Met root kun je ze ook helemaal uitschakelen.", style = Carro.type.body, color = CarroColors.TextDim)
    Spacer(Modifier.height(16.dp))
    androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(apps, key = { it.pkg }) { a ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CarroColors.SurfaceHigh).padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(a.label, style = Carro.type.body, color = CarroColors.Text, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text(a.pkg + (if (a.system) " · systeem" else ""), style = Carro.type.label, color = CarroColors.TextMuted, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                if (hasRoot) {
                    Box(Modifier.pressable(sound = SoundFx.Kind.OPEN) { actions.setAppEnabled(a.pkg, false) }.padding(horizontal = 10.dp)) {
                        Text("Uitschakelen", style = Carro.type.label, color = CarroColors.RedOnDark)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.pressable(sound = SoundFx.Kind.TOGGLE) { actions.setAppHidden(a.pkg, !a.hidden) }) { CarroSwitch(a.hidden) }
                    Text(if (a.hidden) "verborgen" else "zichtbaar", style = Carro.type.label.copy(fontSize = 11.sp), color = CarroColors.TextMuted)
                }
            }
        }
    }
}

// ------------------------------------------------------------------------- terminal

@Composable
private fun ColumnScope.TerminalSection(output: String, actions: DevActions) {
    var cmd by androidx.compose.runtime.remember { mutableStateOf("") }
    val scroll = androidx.compose.foundation.rememberScrollState()
    androidx.compose.runtime.LaunchedEffect(output) { scroll.scrollTo(scroll.maxValue) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Terminal", style = Carro.type.headline, color = CarroColors.Text)
        Spacer(Modifier.weight(1f))
        Box(Modifier.clip(RoundedCornerShape(100.dp)).background(CarroColors.SurfaceHigher).pressable(sound = SoundFx.Kind.BACK) { actions.clearTerminal() }.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Wissen", style = Carro.type.label, color = CarroColors.Text)
        }
    }
    Spacer(Modifier.height(12.dp))
    Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(androidx.compose.ui.graphics.Color(0xFF0C0C0C)).padding(14.dp)) {
        Text(output, style = androidx.compose.ui.text.TextStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 13.sp), color = androidx.compose.ui.graphics.Color(0xFFD6D6D6), modifier = Modifier.verticalScroll(scroll))
    }
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.text.BasicTextField(
            value = cmd, onValueChange = { cmd = it }, singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 15.sp, color = CarroColors.Text),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(CarroColors.Red),
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(CarroColors.SurfaceHigh).padding(horizontal = 16.dp, vertical = 14.dp),
            decorationBox = { inner -> if (cmd.isEmpty()) Text("bijv. getprop ro.product.model", style = Carro.type.body, color = CarroColors.TextMuted); inner() },
        )
        Spacer(Modifier.width(12.dp))
        Box(Modifier.clip(RoundedCornerShape(12.dp)).background(CarroColors.redGradient).pressable(sound = SoundFx.Kind.OPEN) { actions.runCommand(cmd); cmd = "" }.padding(horizontal = 22.dp, vertical = 14.dp)) {
            Text("Uitvoeren", style = Carro.type.label, color = androidx.compose.ui.graphics.Color.White)
        }
    }
}

// ------------------------------------------------------------------------- root & systeem

@Composable
private fun ColumnScope.RootSection(r: RootState, podofoMode: Boolean, actions: DevActions) {
    Text("Root & systeem", style = Carro.type.headline, color = CarroColors.Text)
    Text(
        when (r.root) {
            true -> "Root beschikbaar: deze acties werken direct."
            false -> "Geen root op deze unit. Gebruik dan 'carro-tools' op de PC (via adb) voor deze acties."
            null -> "Root controleren…"
        },
        style = Carro.type.body, color = CarroColors.TextDim,
    )
    Spacer(Modifier.height(16.dp))
    Card {
        Toggle(
            "Podofo-modus",
            "Zet alles aan voor het volledige Carro-belscherm op Podofo/Jancar-units: belscherm boven alles, bellen via de Bluetooth-dienst, audio blijft actief.",
            podofoMode,
        ) { actions.setPodofoMode(it) }
        Link("Terug naar standaardinstellingen", "Zet Podofo-modus uit en herstelt de normale instellingen") { actions.resetToDefaults() }
    }
    Spacer(Modifier.height(16.dp))
    Card(Modifier.verticalScroll(rememberScrollState())) {
        Link("Root controleren", when (r.root) { true -> "Beschikbaar"; false -> "Niet beschikbaar"; null -> "…" }) { actions.checkRoot() }
        if (r.launchers.isNotEmpty()) Link("Gevonden launchers", r.launchers.joinToString() + if (r.kept.isNotEmpty()) " · blijft aan: " + r.kept.joinToString() else "") { }
        Link("Oude launcher uitschakelen", "Fabriekslauncher uit, Carro blijft het startscherm") { actions.disableOldLaunchers() }
        if (r.disabled.isNotEmpty()) Link("Oude launcher herstellen", "Uitgeschakeld: " + r.disabled.joinToString()) { actions.restoreOldLaunchers() }
        Link(if (r.bootAnimInstalled) "Bootanimatie opnieuw installeren" else "Carro-bootanimatie installeren", "Geanimeerd logo tijdens het opstarten") { actions.installBootAnimation() }
        if (r.bootAnimInstalled) Link("Originele bootanimatie terugzetten", null) { actions.restoreBootAnimation() }
        r.vendorCallUiDisabled?.let { off ->
            Link(
                if (off) "Junsun-belscherm weer aanzetten" else "Junsun-belscherm uitschakelen",
                "De 'Call Active'-popup van de fabriek. Bellen via Carro blijft werken.",
            ) { actions.setVendorCallUi(!off) }
        }
    }
}

// ------------------------------------------------------------------------- beveiliging

@Composable
private fun ColumnScope.Security(isDefaultPin: Boolean, actions: DevActions) {
    Text("Beveiliging", style = Carro.type.headline, color = CarroColors.Text)
    Spacer(Modifier.height(16.dp))
    if (isDefaultPin) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0x33F7B731)).padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Warning, null, tint = CarroColors.Warning)
            Spacer(Modifier.width(14.dp))
            Text("De standaard-pincode is nog actief. Wijzig hem als deze unit bij een klant komt.", style = Carro.type.label, color = CarroColors.Text)
        }
        Spacer(Modifier.height(12.dp))
    }
    Card {
        Link("Pincode wijzigen", "4 tot 8 cijfers") { actions.changePin() }
        Link("Nu vergrendelen", "Dev Settings vergrendelt ook automatisch zodra je hem verlaat") { actions.lockNow() }
    }
}

// ------------------------------------------------------------------------- bouwstenen

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(CarroColors.Surface).padding(vertical = 6.dp), content = content)
}

@Composable
private fun Toggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(pressedScale = 0.98f, sound = SoundFx.Kind.TOGGLE) { onChange(!checked) }.padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Carro.type.body, color = CarroColors.Text)
            Text(subtitle, style = Carro.type.label, color = CarroColors.TextMuted)
        }
        CarroSwitch(checked)
    }
}

@Composable
private fun Link(title: String, subtitle: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(pressedScale = 0.98f, sound = SoundFx.Kind.OPEN, onClick = onClick).padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Carro.type.body, color = CarroColors.Text)
            subtitle?.let { Text(it, style = Carro.type.label, color = CarroColors.TextMuted) }
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = CarroColors.TextMuted)
    }
}

@Composable
private fun Pill(text: String, primary: Boolean, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(100.dp))
            .background(if (primary) CarroColors.redGradient else androidx.compose.ui.graphics.SolidColor(CarroColors.SurfaceHigher))
            .pressable(enabled = enabled, sound = if (primary) SoundFx.Kind.OPEN else SoundFx.Kind.TAP, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Carro.type.label, color = if (enabled) Color.White else CarroColors.TextMuted) }
}
