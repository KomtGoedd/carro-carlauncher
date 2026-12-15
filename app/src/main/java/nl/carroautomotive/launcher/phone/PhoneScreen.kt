package nl.carroautomotive.launcher.phone

import nl.carroautomotive.launcher.ui.components.ambientFloat
import nl.carroautomotive.launcher.ui.components.tickingClock

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nl.carroautomotive.launcher.sound.SoundFx
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class PhoneTab(val title: String, val icon: ImageVector) {
    KEYPAD("Toetsenblok", Icons.Rounded.Dialpad),
    RECENTS("Recent", Icons.Rounded.History),
    CONTACTS("Contacten", Icons.Rounded.Contacts),
    FAVORITES("Favorieten", Icons.Rounded.Star),
    DEVICES("Apparaten", Icons.Rounded.Bluetooth),
}

@Immutable
data class PhoneUiState(
    val status: PhoneStatus = PhoneStatus(),
    val contacts: List<Contact> = emptyList(),
    val recents: List<CallEntry> = emptyList(),
    val phones: List<BtPhone> = emptyList(),
    val calls: List<CallUi> = emptyList(),
    val audio: AudioUi = AudioUi(),
    val nowMs: Long = System.currentTimeMillis(),
)

interface PhoneActions {
    fun close()
    fun call(number: String)
    fun answer(id: Int)
    fun reject(id: Int)
    fun hangup(id: Int)
    fun hold(id: Int, on: Boolean)
    fun dtmf(id: Int, digit: Char)
    fun setMuted(on: Boolean)
    fun setViaPhone(on: Boolean)
    fun makeDefault()
    fun grantPermissions()
    fun pair()
    fun openVendor(screen: VendorScreen)
    fun allowOverlay() {}

    enum class VendorScreen { DIAL, CONTACTS, RECENTS, DEVICES, MUSIC }

    companion object {
        val None = object : PhoneActions {
            override fun close() = Unit
            override fun call(number: String) = Unit
            override fun answer(id: Int) = Unit
            override fun reject(id: Int) = Unit
            override fun hangup(id: Int) = Unit
            override fun hold(id: Int, on: Boolean) = Unit
            override fun dtmf(id: Int, digit: Char) = Unit
            override fun setMuted(on: Boolean) = Unit
            override fun setViaPhone(on: Boolean) = Unit
            override fun makeDefault() = Unit
            override fun grantPermissions() = Unit
            override fun pair() = Unit
            override fun openVendor(screen: VendorScreen) = Unit
        }
    }
}

private val Green = Color(0xFF22C55E)
private val GreenDark = Color(0xFF15803D)

@Composable
fun PhoneScreen(state: PhoneUiState, tab: PhoneTab, onTab: (PhoneTab) -> Unit, actions: PhoneActions, prefill: String = "") {
    Box(Modifier.fillMaxSize().background(CarroColors.Black)) {
        Row(Modifier.fillMaxSize()) {
            Rail(state, tab, onTab, actions)
            AnimatedContent(
                tab,
                transitionSpec = { (fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 14 }) togetherWith fadeOut(tween(120)) },
                label = "phonetab",
                modifier = Modifier.weight(1f).fillMaxHeight(),
            ) { t ->
                Column(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp)) {
                    RouteBanner(state.status, actions)
                    when (t) {
                        PhoneTab.KEYPAD -> Keypad(state, actions, prefill)
                        PhoneTab.RECENTS -> Recents(state, actions)
                        PhoneTab.CONTACTS -> Contacts(state, actions)
                        PhoneTab.FAVORITES -> Favorites(state, actions)
                        PhoneTab.DEVICES -> Devices(state, actions)
                    }
                }
            }
        }
        val call = state.calls.firstOrNull { it.state == CallUi.State.RINGING } ?: state.calls.firstOrNull()
        AnimatedVisibility(
            call != null,
            enter = fadeIn(tween(250)) + slideInVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 8 },
            exit = fadeOut(tween(220)),
        ) {
            var last by remember { mutableStateOf(call) }
            if (call != null) last = call
            last?.let { InCall(it, state.calls.size, state.audio, actions) }
        }
    }
}

// ====================================================================== navigatie

@Composable
private fun Rail(state: PhoneUiState, tab: PhoneTab, onTab: (PhoneTab) -> Unit, actions: PhoneActions) {
    Column(Modifier.width(272.dp).fillMaxHeight().background(CarroColors.Surface).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(CarroColors.SurfaceHigher).pressable(sound = SoundFx.Kind.BACK) { actions.close() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Terug", tint = CarroColors.Text) }
            Spacer(Modifier.width(14.dp))
            Column {
                Text("CARRO", style = Carro.type.caption, color = CarroColors.RedOnDark)
                Text("Telefoon", style = Carro.type.title, color = CarroColors.Text)
            }
        }
        Spacer(Modifier.height(18.dp))
        ConnectedChip(state.phones.firstOrNull { it.connected }) { onTab(PhoneTab.DEVICES) }
        Spacer(Modifier.height(18.dp))
        val idx = PhoneTab.entries.indexOf(tab)
        val y by animateDpAsState(60.dp * idx, spring(dampingRatio = 0.75f, stiffness = 420f), label = "phonenav")
        Box {
            Box(Modifier.offset(y = y).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp)).background(CarroColors.redGradient))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PhoneTab.entries.forEach { t ->
                    val sel = t == tab
                    Row(
                        Modifier.fillMaxWidth().height(52.dp).pressable(pressedScale = 0.97f) { onTab(t) }.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(t.icon, null, tint = if (sel) Color.White else CarroColors.TextDim, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(14.dp))
                        Text(t.title, style = Carro.type.label, color = if (sel) Color.White else CarroColors.TextDim)
                        if (t == PhoneTab.RECENTS) {
                            val missed = state.recents.takeWhile { it.type == CallEntry.Type.MISSED }.size
                            if (missed > 0) {
                                Spacer(Modifier.weight(1f))
                                Box(
                                    Modifier.clip(CircleShape).background(if (sel) Color.White else CarroColors.Red).padding(horizontal = 8.dp, vertical = 2.dp),
                                ) { Text("$missed", style = Carro.type.label.copy(fontSize = 12.sp), color = if (sel) CarroColors.Red else Color.White) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedChip(phone: BtPhone?, onClick: () -> Unit) {
    val dot = if (phone != null) Green else CarroColors.TextMuted
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CarroColors.SurfaceHigh)
            .pressable(pressedScale = 0.98f, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.PhoneAndroid, null, tint = CarroColors.Text, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(phone?.name ?: "Geen telefoon", style = Carro.type.label, color = CarroColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (phone != null) "Verbonden" else "Tik om te koppelen", style = Carro.type.label.copy(fontSize = 12.sp), color = CarroColors.TextDim)
        }
        Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
    }
}

/** Uitleg + één knop als bellen niet via de mooiste route loopt. */
@Composable
private fun RouteBanner(s: PhoneStatus, actions: PhoneActions) {
    val (text, cta, onClick) = when {
        !s.contactsAllowed || !s.callLogAllowed -> Triple("Geef Carro toegang tot contacten en oproepen.", "Toestaan", actions::grantPermissions)
        s.route == CallRoute.HFP && !s.overlayAllowed -> Triple("Laat het Carro-belscherm boven alles verschijnen (verbergt de Junsun-popup).", "Toestaan", actions::allowOverlay)
        s.route == CallRoute.HFP -> return
        !s.isDefaultDialer -> Triple("Maak Carro de standaard telefoon-app voor het Carro-belscherm.", "Instellen", actions::makeDefault)
        s.route == CallRoute.VENDOR -> Triple("Gesprekken lopen via de Bluetooth-app van de headunit.", "Openen", { actions.openVendor(PhoneActions.VendorScreen.DIAL) })
        else -> return
    }
    Row(
        Modifier.fillMaxWidth().padding(bottom = 16.dp).clip(RoundedCornerShape(18.dp)).background(CarroColors.accent(0.12f))
            .border(1.dp, CarroColors.accent(0.2f), RoundedCornerShape(18.dp)).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = Carro.type.label, color = CarroColors.Text, modifier = Modifier.weight(1f))
        Box(
            Modifier.clip(RoundedCornerShape(100.dp)).background(CarroColors.redGradient)
                .pressable(sound = SoundFx.Kind.OPEN) { onClick() }.padding(horizontal = 18.dp, vertical = 8.dp),
        ) { Text(cta, style = Carro.type.label, color = Color.White) }
    }
}

// ====================================================================== toetsenblok

private val keys = listOf(
    '1' to "", '2' to "ABC", '3' to "DEF",
    '4' to "GHI", '5' to "JKL", '6' to "MNO",
    '7' to "PQRS", '8' to "TUV", '9' to "WXYZ",
    '*' to "", '0' to "+", '#' to "",
)

@Composable
private fun Keypad(state: PhoneUiState, actions: PhoneActions, prefill: String) {
    var number by remember(prefill) { mutableStateOf(prefill) }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Column(Modifier.width(360.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
                AnimatedContent(number.isEmpty(), label = "nr") { empty ->
                    Text(
                        if (empty) "Voer een nummer in" else PhoneNumbers.format(number),
                        style = if (empty) Carro.type.body.copy(color = CarroColors.TextMuted) else Carro.type.headline.copy(fontSize = 34.sp),
                        color = if (empty) CarroColors.TextMuted else CarroColors.Text,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                keys.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        row.forEach { (d, letters) ->
                            Key(d, letters, onLong = { if (d == '0') number += "+" }) { number += d }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Spacer(Modifier.size(86.dp))
                RoundButton(Icons.Rounded.Call, Brush.linearGradient(listOf(Green, GreenDark)), 86.dp, "Bellen", enabled = number.isNotEmpty()) {
                    actions.call(number)
                }
                Box(Modifier.size(86.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.animation.AnimatedVisibility(number.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                        Box(
                            Modifier.size(64.dp).clip(CircleShape).pressable(sound = SoundFx.Kind.BACK, onLongClick = { number = "" }) { number = number.dropLast(1) },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.AutoMirrored.Rounded.Backspace, "Wissen", tint = CarroColors.TextDim, modifier = Modifier.size(28.dp)) }
                    }
                }
            }
        }
        // T9-suggesties: tik = bellen
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Text(if (number.isEmpty()) "SNEL BELLEN" else "SUGGESTIES", style = Carro.type.caption, color = CarroColors.TextMuted)
            Spacer(Modifier.height(12.dp))
            val list = remember(number, state.contacts, state.recents) {
                if (number.isEmpty()) {
                    (state.contacts.filter { it.starred } + state.recents.mapNotNull { r -> state.contacts.firstOrNull { PhoneNumbers.same(it.number, r.number) } })
                        .distinctBy { it.id }.take(6)
                } else state.contacts.filter { T9.matches(it.name, number, it.number) }.take(6)
            }
            if (list.isEmpty()) {
                Text(
                    if (state.contacts.isEmpty()) "Contacten verschijnen hier zodra je telefoon verbonden is." else "Geen contact gevonden.",
                    style = Carro.type.body, color = CarroColors.TextMuted,
                )
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list, key = { it.id.toString() + it.number }) { c ->
                    PersonRow(c.name, PhoneNumbers.format(c.number), null, onCall = { actions.call(c.number) })
                }
            }
        }
    }
}

@Composable
private fun Key(d: Char, letters: String, onLong: () -> Unit, onClick: () -> Unit) {
    Box(
        Modifier.size(86.dp, 64.dp).clip(RoundedCornerShape(22.dp)).background(CarroColors.SurfaceHigh)
            .pressable(pressedScale = 0.92f, onLongClick = onLong, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$d", style = Carro.type.headline.copy(fontSize = 28.sp), color = CarroColors.Text)
            if (letters.isNotEmpty()) Text(letters, style = Carro.type.caption.copy(fontSize = 10.sp, letterSpacing = 1.5.sp), color = CarroColors.TextMuted)
        }
    }
}

// ====================================================================== lijsten

@Composable
private fun Recents(state: PhoneUiState, actions: PhoneActions) {
    val groups = remember(state.recents, state.contacts, state.nowMs) {
        val named = state.recents.map { r ->
            if (r.name.isNullOrBlank()) r.copy(name = state.contacts.firstOrNull { PhoneNumbers.same(it.number, r.number) }?.name) else r
        }
        RecentCalls.group(named, state.nowMs)
    }
    Header("Recente oproepen")
    if (groups.isEmpty()) {
        Empty(
            if (state.status.callLogAllowed) "Nog geen oproepen. Je belgeschiedenis verschijnt hier zodra je telefoon verbonden is." else "Geef toegang tot oproepen om je belgeschiedenis te zien.",
            state.status.vendor?.recents?.let { "Bekijk in de Bluetooth-app" to { actions.openVendor(PhoneActions.VendorScreen.RECENTS) } },
        )
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        var lastSection: String? = null
        groups.forEach { g ->
            if (g.section != lastSection) {
                lastSection = g.section
                item(key = "s-" + g.section) { Text(g.section.uppercase(), style = Carro.type.caption, color = CarroColors.TextMuted, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)) }
            }
            item(key = "${g.number}-${g.timeMs}") {
                val (icon, tint, label) = when (g.type) {
                    CallEntry.Type.MISSED -> Triple(Icons.AutoMirrored.Rounded.CallMissed, CarroColors.RedOnDark, "Gemist")
                    CallEntry.Type.REJECTED -> Triple(Icons.Rounded.PhoneDisabled, CarroColors.TextMuted, "Geweigerd")
                    CallEntry.Type.OUTGOING -> Triple(Icons.AutoMirrored.Rounded.CallMade, CarroColors.TextDim, "Uitgaand")
                    CallEntry.Type.INCOMING -> Triple(Icons.AutoMirrored.Rounded.CallReceived, CarroColors.TextDim, "Inkomend")
                }
                val when_ = timeLabel(g.timeMs, state.nowMs)
                PersonRow(
                    title = g.title + if (g.count > 1) "  (${g.count})" else "",
                    subtitle = "$label · $when_",
                    typeIcon = icon to tint,
                    titleColor = if (g.type == CallEntry.Type.MISSED) CarroColors.RedOnDark else CarroColors.Text,
                    initialsFrom = if (g.known) g.title else null,
                    onCall = { actions.call(g.number) },
                )
            }
        }
    }
}

@Composable
private fun Contacts(state: PhoneUiState, actions: PhoneActions) {
    Header("Contacten", trailing = if (state.contacts.isNotEmpty()) "${state.contacts.size}" else null)
    if (state.contacts.isEmpty()) {
        Empty(
            if (state.status.contactsAllowed) "Nog geen contacten. Sta op je telefoon 'Contacten delen' toe bij het koppelen; ze verschijnen dan automatisch." else "Geef toegang tot contacten om je telefoonboek te zien.",
            state.status.vendor?.contacts?.let { "Bekijk in de Bluetooth-app" to { actions.openVendor(PhoneActions.VendorScreen.CONTACTS) } },
        )
        return
    }
    val letters = remember(state.contacts) {
        state.contacts.mapIndexedNotNull { i, c ->
            val l = c.name.first().uppercaseChar().let { if (it.isLetter()) it else '#' }
            l to i
        }.distinctBy { it.first }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    Row(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(state.contacts, key = { it.id.toString() + it.number }) { c ->
                PersonRow(c.name, PhoneNumbers.format(c.number), null, star = c.starred, onCall = { actions.call(c.number) })
            }
        }
        // Snel naar letter: groot genoeg om tijdens het rijden te raken
        Column(Modifier.width(44.dp).fillMaxHeight().padding(start = 8.dp), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
            letters.forEach { (l, i) ->
                Text(
                    "$l", style = Carro.type.label.copy(fontSize = 13.sp), color = CarroColors.TextDim,
                    modifier = Modifier.pressable(pressedScale = 0.8f) { scope.launch { listState.animateScrollToItem(i) } }.padding(2.dp),
                )
            }
        }
    }
}

@Composable
private fun Favorites(state: PhoneUiState, actions: PhoneActions) {
    val favs = state.contacts.filter { it.starred }
    Header("Favorieten")
    if (favs.isEmpty()) {
        Empty("Markeer contacten als favoriet op je telefoon (ster). Ze verschijnen hier als grote tegels.", null)
        return
    }
    LazyVerticalGrid(GridCells.Fixed(4), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items(favs, key = { it.id.toString() + it.number }) { c ->
            Column(
                Modifier.aspectRatio(1.05f).clip(RoundedCornerShape(24.dp)).background(CarroColors.cardGradient)
                    .border(1.dp, CarroColors.BorderSoft, RoundedCornerShape(24.dp))
                    .pressable(sound = SoundFx.Kind.OPEN) { actions.call(c.number) }.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Avatar(c.name, 72.dp)
                Spacer(Modifier.height(12.dp))
                Text(c.name, style = Carro.type.label, color = CarroColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun Devices(state: PhoneUiState, actions: PhoneActions) {
    Header("Apparaten")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (state.phones.isEmpty()) Text("Nog geen telefoons gekoppeld.", style = Carro.type.body, color = CarroColors.TextMuted)
        state.phones.forEach { p ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CarroColors.SurfaceHigh).padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.PhoneAndroid, null, tint = if (p.connected) Green else CarroColors.TextDim, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = Carro.type.title.copy(fontSize = 18.sp), color = CarroColors.Text)
                    Text(if (p.connected) "Verbonden" else "Gekoppeld, niet verbonden", style = Carro.type.label, color = CarroColors.TextDim)
                }
            }
        }
        Row(
            Modifier.clip(RoundedCornerShape(100.dp)).background(CarroColors.redGradient).pressable(sound = SoundFx.Kind.OPEN) { actions.pair() }
                .padding(horizontal = 22.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Nieuwe telefoon koppelen", style = Carro.type.label, color = Color.White)
        }
        Spacer(Modifier.height(10.dp))
        val s = state.status
        Text("BELLEN", style = Carro.type.caption, color = CarroColors.TextMuted)
        Text(
            when (s.route) {
                CallRoute.ANDROID -> "Gesprekken lopen via Carro. Inkomende oproepen verschijnen op het Carro-belscherm."
                CallRoute.HFP -> "Carro bestuurt de Bluetooth-belfunctie van de headunit direct: bellen, opnemen en ophangen gaan via het Carro-belscherm."
                CallRoute.VENDOR -> "Gesprekken lopen via de Bluetooth-app van de headunit (${s.vendor?.pkg}). Carro opent die bij bellen."
                CallRoute.NONE -> "Nog geen belroute gevonden. Koppel een telefoon en maak Carro de standaard telefoon-app."
            },
            style = Carro.type.body, color = CarroColors.TextDim,
        )
    }
}

// ====================================================================== bouwstenen

@Composable
private fun Header(title: String, trailing: String? = null) {
    Row(Modifier.padding(bottom = 14.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, style = Carro.type.headline, color = CarroColors.Text)
        trailing?.let { Spacer(Modifier.width(10.dp)); Text(it, style = Carro.type.label, color = CarroColors.TextMuted, modifier = Modifier.padding(bottom = 4.dp)) }
    }
}

@Composable
private fun Empty(text: String, action: Pair<String, () -> Unit>?) {
    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.Start) {
        Text(text, style = Carro.type.body, color = CarroColors.TextDim, modifier = Modifier.fillMaxWidth(0.75f))
        action?.let { (label, onClick) ->
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.clip(RoundedCornerShape(100.dp)).background(CarroColors.SurfaceHigher).pressable(sound = SoundFx.Kind.OPEN, onClick = onClick)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) { Text(label, style = Carro.type.label, color = CarroColors.Text) }
        }
    }
}

@Composable
private fun PersonRow(
    title: String,
    subtitle: String,
    typeIcon: Pair<ImageVector, Color>?,
    star: Boolean = false,
    titleColor: Color = CarroColors.Text,
    initialsFrom: String? = title,
    onCall: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CarroColors.SurfaceHigh)
            .pressable(pressedScale = 0.98f, sound = SoundFx.Kind.OPEN, onClick = onCall).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(initialsFrom, 46.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = Carro.type.title.copy(fontSize = 18.sp), color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (star) { Spacer(Modifier.width(6.dp)); Icon(Icons.Rounded.Star, null, tint = CarroColors.Warning, modifier = Modifier.size(16.dp)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                typeIcon?.let { (i, t) -> Icon(i, null, tint = t, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(6.dp)) }
                Text(subtitle, style = Carro.type.label, color = CarroColors.TextDim, maxLines = 1)
            }
        }
        Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0x2622C55E)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Call, "Bellen", tint = Green, modifier = Modifier.size(22.dp))
        }
    }
}

private val avatarColors = listOf(
    Color(0xFFB91C1C), Color(0xFF9A3412), Color(0xFF7C2D12), Color(0xFF831843), Color(0xFF4C1D95), Color(0xFF1E3A8A), Color(0xFF134E4A), Color(0xFF3F3F46),
)

@Composable
private fun Avatar(name: String?, size: androidx.compose.ui.unit.Dp) {
    val initials = name?.split(' ')?.filter { it.isNotEmpty() && it.first().isLetter() }?.let { w ->
        (w.firstOrNull()?.take(1).orEmpty() + (if (w.size > 1) w.last().take(1) else "")).uppercase()
    }.orEmpty()
    val color = if (initials.isEmpty()) CarroColors.SurfaceHigher else avatarColors[(name.hashCode() and 0x7fffffff) % avatarColors.size]
    Box(
        Modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.6f)))),
        contentAlignment = Alignment.Center,
    ) {
        if (initials.isNotEmpty()) Text(initials, style = Carro.type.title.copy(fontSize = (size.value * 0.38f).sp), color = Color.White)
        else Icon(Icons.Rounded.PhoneAndroid, null, tint = CarroColors.TextDim, modifier = Modifier.size(size * 0.45f))
    }
}

@Composable
private fun RoundButton(
    icon: ImageVector,
    brush: Brush,
    size: androidx.compose.ui.unit.Dp,
    label: String,
    enabled: Boolean = true,
    iconTint: Color = Color.White,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(size).graphicsLayer { alpha = if (enabled) 1f else 0.35f }.clip(CircleShape).background(brush)
            .pressable(sound = SoundFx.Kind.OPEN, pressedScale = 0.9f, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = iconTint, modifier = Modifier.size(size * 0.42f)) }
}

private fun timeLabel(ms: Long, now: Long): String {
    val nl = Locale("nl", "NL")
    return when (RecentCalls.section(ms, now, TimeZone.getDefault())) {
        "Vandaag" -> SimpleDateFormat("HH:mm", nl).format(Date(ms))
        "Gisteren" -> "gisteren " + SimpleDateFormat("HH:mm", nl).format(Date(ms))
        else -> SimpleDateFormat("d MMM", nl).format(Date(ms))
    }
}

// ====================================================================== belscherm

@Composable
internal fun InCall(call: CallUi, count: Int, audio: AudioUi, actions: PhoneActions, onMinimize: (() -> Unit)? = null) {
    val preview = LocalInspectionMode.current
    // De gespreksduur loopt altijd (in elke prestatiestand); alleen previews tonen een vaste 1:23.
    val now = tickingClock(call.state == CallUi.State.ACTIVE && !preview, { System.currentTimeMillis() }, key = call.connectedAt)
    var showKeys by remember { mutableStateOf(false) }

    Box(
        Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(CarroColors.accentShade(0.22f), CarroColors.accentShade(0.07f), CarroColors.Black), radius = 1100f))
            .pressable(pressedScale = 1f, sound = SoundFx.Kind.TAP) { /* vangt tikken af */ },
    ) {
        // Verkleinen tot een balk bovenin (bijv. om de navigatie te zien tijdens het bellen)
        if (onMinimize != null && call.state != CallUi.State.RINGING) {
            Box(
                Modifier.align(Alignment.TopStart).padding(24.dp).clip(RoundedCornerShape(100.dp)).background(CarroColors.Text.copy(alpha = 0.13f))
                    .pressable(sound = SoundFx.Kind.BACK, onClick = onMinimize).padding(horizontal = 20.dp, vertical = 12.dp),
            ) { Text("Verkleinen", style = Carro.type.label, color = CarroColors.Text) }
        }
        Row(Modifier.fillMaxSize().padding(48.dp), verticalAlignment = Alignment.CenterVertically) {
            // ------------- wie
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    if (call.state == CallUi.State.RINGING || call.state == CallUi.State.DIALING) CallHalo(150.dp, incoming = call.state == CallUi.State.RINGING)
                    Avatar(call.name ?: call.title.takeIf { call.name != null }, 150.dp)
                }
                Spacer(Modifier.height(28.dp))
                Text(
                    call.title, color = CarroColors.Text, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    style = Carro.type.headline.copy(fontSize = if (call.title.length > 18) 28.sp else 38.sp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                val sub = when (call.state) {
                    CallUi.State.RINGING -> "Inkomend gesprek"
                    CallUi.State.DIALING -> "Bellen…"
                    CallUi.State.HOLDING -> "In de wacht"
                    CallUi.State.ACTIVE -> CallClock.format(((if (preview) call.connectedAt + 83_000 else now) - call.connectedAt).coerceAtLeast(0) / 1000)
                    CallUi.State.ENDED -> "Beëindigd"
                }
                Text(sub, style = Carro.type.title, color = if (call.state == CallUi.State.ACTIVE) CarroColors.Text else CarroColors.RedOnDark)
                if (call.name != null && PhoneNumbers.plausible(call.number)) {
                    Spacer(Modifier.height(4.dp))
                    Text(PhoneNumbers.format(call.number), style = Carro.type.label, color = CarroColors.TextDim)
                }
                if (count > 1) {
                    Spacer(Modifier.height(10.dp))
                    Text("+${count - 1} ander gesprek", style = Carro.type.label, color = CarroColors.TextMuted)
                }
            }
            // ------------- bediening
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (call.state == CallUi.State.RINGING) {
                    Row(horizontalArrangement = Arrangement.spacedBy(64.dp), verticalAlignment = Alignment.CenterVertically) {
                        Labeled("Weigeren") { RoundButton(Icons.Rounded.CallEnd, Brush.linearGradient(listOf(CarroColors.RedLight, CarroColors.RedDark)), 110.dp, "Weigeren") { actions.reject(call.id) } }
                        Labeled("Opnemen") {
                            val pulse by ambientFloat(still = 1f, from = 1f, to = 1.07f, infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "ans")
                            Box(Modifier.scale(pulse)) { RoundButton(Icons.Rounded.Call, Brush.linearGradient(listOf(Green, GreenDark)), 110.dp, "Opnemen") { actions.answer(call.id) } }
                        }
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedContent(showKeys, label = "dtmf") { keysOn ->
                            if (keysOn) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    keys.chunked(3).forEach { row ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                            row.forEach { (d, l) -> Key(d, l, onLong = {}) { actions.dtmf(call.id, d) } }
                                        }
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                                        Toggle(if (audio.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic, if (audio.muted) "Dempen uit" else "Dempen", audio.muted) { actions.setMuted(!audio.muted) }
                                        Toggle(Icons.Rounded.Dialpad, "Toetsen", false) { showKeys = true }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                                        Toggle(Icons.Rounded.PhoneAndroid, "Via telefoon", audio.viaPhone, enabled = audio.canRoute) { actions.setViaPhone(!audio.viaPhone) }
                                        Toggle(Icons.Rounded.Pause, if (call.state == CallUi.State.HOLDING) "Hervatten" else "Wacht", call.state == CallUi.State.HOLDING, enabled = call.canHold) {
                                            actions.hold(call.id, call.state != CallUi.State.HOLDING)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(28.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            if (showKeys) Text("Verbergen", style = Carro.type.label, color = CarroColors.TextDim, modifier = Modifier.pressable(sound = SoundFx.Kind.BACK) { showKeys = false }.padding(12.dp))
                            RoundButton(Icons.Rounded.CallEnd, Brush.linearGradient(listOf(CarroColors.RedLight, CarroColors.RedDark)), 96.dp, "Ophangen") { actions.hangup(call.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Labeled(label: String, content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        content()
        Spacer(Modifier.height(12.dp))
        Text(label, style = Carro.type.label, color = CarroColors.TextDim)
    }
}

@Composable
private fun Toggle(icon: ImageVector, label: String, on: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(110.dp).graphicsLayer { alpha = if (enabled) 1f else 0.35f }) {
        Box(
            Modifier.size(84.dp).clip(CircleShape).background(if (on) CarroColors.Text else CarroColors.Text.copy(alpha = 0.1f))
                .pressable(sound = SoundFx.Kind.TOGGLE, enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, label, tint = if (on) CarroColors.Black else CarroColors.Text, modifier = Modifier.size(32.dp)) }
        Spacer(Modifier.height(10.dp))
        Text(label, style = Carro.type.label, color = CarroColors.TextDim, maxLines = 1)
    }
}

/**
 * 'Ademende' ring om de profielfoto bij een inkomend of uitgaand gesprek: hij beweegt naar de foto
 * toe en weer weg, met een zachte gloed. Alles in de tekenstap (geen recompositie per frame), en
 * alleen zolang er overgaan/bellen is, dus licht genoeg voor de zwakke GPU's van headunits.
 */
@Composable
private fun CallHalo(avatar: androidx.compose.ui.unit.Dp, incoming: Boolean) {
    val preview = LocalInspectionMode.current
    val p: androidx.compose.runtime.State<Float> = if (preview) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0.35f) }
    } else {
        androidx.compose.animation.core.rememberInfiniteTransition(label = "halo").animateFloat(
            0f, 1f, infiniteRepeatable(tween(if (incoming) 900 else 1300, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "halo",
        )
    }
    val accent = CarroColors.Red
    Box(
        Modifier.size(avatar).drawBehind {
            val t = p.value
            val base = size.minDimension / 2
            val r = base + androidx.compose.ui.util.lerp(6.dp.toPx(), 30.dp.toPx(), t)
            val glow = r + 20.dp.toPx()
            // Gloed vanaf de rand van de foto (het midden zit er toch onder), sterker als de ring dichtbij is
            val c = accent.copy(alpha = 0.12f + 0.30f * (1 - t))
            drawCircle(Brush.radialGradient(0f to c, base / glow to c, 1f to Color.Transparent, center = center, radius = glow), glow)
            drawCircle(accent.copy(alpha = 0.14f), base + 36.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            drawCircle(
                accent.copy(alpha = 0.95f - 0.55f * t), r,
                style = androidx.compose.ui.graphics.drawscope.Stroke(androidx.compose.ui.util.lerp(5.dp.toPx(), 2.dp.toPx(), t)),
            )
        },
    )
}
