package nl.carroautomotive.launcher.phone

import java.util.TimeZone

/** Pure logica van Carro Telefoon (zonder Android-afhankelijkheden, volledig getest). */

/** Zoeken op het toetsenblok: cijfers matchen op naam (T9) én op het nummer zelf. */
object T9 {
    private val keys = mapOf(
        '2' to "abc", '3' to "def", '4' to "ghi", '5' to "jkl",
        '6' to "mno", '7' to "pqrs", '8' to "tuv", '9' to "wxyz",
    )
    private val letterToDigit: Map<Char, Char> = keys.flatMap { (d, ls) -> ls.map { it to d } }.toMap()

    fun digits(word: String): String = word.lowercase().mapNotNull { c ->
        when {
            c.isDigit() -> c
            else -> letterToDigit[stripAccent(c)]
        }
    }.joinToString("")

    fun matches(name: String, query: String, number: String? = null): Boolean {
        if (query.isEmpty()) return true
        val q = query.filter { it.isDigit() }
        if (q.isEmpty()) return name.contains(query, ignoreCase = true)
        if (name.split(' ', '-', '.', '_').any { it.isNotEmpty() && digits(it).startsWith(q) }) return true
        return number != null && PhoneNumbers.variants(number).any { it.contains(q) }
    }

    private fun stripAccent(c: Char) = when (c) {
        'à', 'á', 'â', 'ä', 'ã' -> 'a'; 'è', 'é', 'ê', 'ë' -> 'e'; 'ì', 'í', 'î', 'ï' -> 'i'
        'ò', 'ó', 'ô', 'ö', 'õ' -> 'o'; 'ù', 'ú', 'û', 'ü' -> 'u'; 'ç' -> 'c'; 'ñ' -> 'n'
        else -> c
    }
}

object PhoneNumbers {
    private val threeDigitAreas = setOf(
        "010", "013", "015", "020", "023", "024", "026", "030", "033", "035", "036", "038", "040", "043",
        "045", "046", "050", "053", "055", "058", "070", "071", "072", "073", "074", "075", "076", "077", "078", "079",
    )

    /** Nederlands nummer zonder landcode ('0612345678'), of null als het een buitenlands nummer is. */
    private fun national(raw: String): String? {
        val d = raw.filter { it.isDigit() }
        val plus = raw.trim().startsWith("+")
        return when {
            plus && d.startsWith("31") -> "0" + d.drop(2)
            !plus && d.startsWith("0031") -> "0" + d.drop(4)
            plus || d.startsWith("00") -> null
            else -> d
        }
    }

    fun format(raw: String): String {
        val trimmed = raw.trim()
        val nat = national(trimmed) ?: return trimmed
        val intl = trimmed.startsWith("+") || trimmed.filter { it.isDigit() }.startsWith("0031")
        val f = formatNational(nat)
        return if (intl && f.startsWith("0")) "+31 " + f.drop(1) else f
    }

    private fun formatNational(n: String): String = when {
        n.length == 10 && n.startsWith("06") -> n.chunked(2).joinToString(" ")
        n.length == 10 && n.take(3) in threeDigitAreas -> "${n.take(3)} ${n.substring(3, 6)} ${n.substring(6)}"
        n.length == 10 && n.startsWith("0") -> "${n.take(4)} ${n.substring(4)}"
        else -> n
    }

    /** Alle schrijfwijzen waarop iemand kan zoeken (cijfers, met en zonder landcode). */
    fun variants(raw: String): List<String> {
        val d = raw.filter { it.isDigit() }
        return listOfNotNull(d, national(raw)).distinct()
    }

    /** Een echt telefoonnummer heeft 3 t/m 15 cijfers (E.164); alles daarbuiten is ruis van de telefoon. */
    fun plausible(raw: String): Boolean = raw.filter { it.isDigit() }.length in 3..15

    fun same(a: String, b: String): Boolean {
        val x = national(a) ?: a.filter { it.isDigit() }
        val y = national(b) ?: b.filter { it.isDigit() }
        if (x.isEmpty() || y.isEmpty()) return false
        return x == y || (x.length >= 9 && y.length >= 9 && x.takeLast(9) == y.takeLast(9))
    }

    /** Wat we werkelijk kiezen: alleen cijfers, *, # en een '+' vooraan. Null bij ongeldige invoer. */
    fun dialable(raw: String): String? {
        val s = raw.trim().filterNot { it in " ()-./" }
        if (s.isEmpty()) return null
        if (s.withIndex().any { (i, c) -> !(c.isDigit() || c == '*' || c == '#' || (c == '+' && i == 0)) }) return null
        return s
    }
}

/** Langs welke weg Carro Telefoon belt. */
enum class CallRoute {
    /** Carro is de standaard telefoon-app en Android geeft Bluetooth-gesprekken door (mooiste route). */
    ANDROID,
    /** Geen Android-telefoondienst (Telecom), maar wel de Bluetooth-belfunctie (HFP-client): Carro stuurt die direct aan. */
    HFP,
    /** Gesprekken lopen via de Bluetooth-app van de fabrikant (Junsun/TS, FYT, …); Carro opent die schermen. */
    VENDOR,
    NONE;

    companion object {
        fun choose(isDefaultDialer: Boolean, btPhoneAccounts: Int, vendor: VendorBt.Screens?, hfp: Boolean = false) = when {
            isDefaultDialer && btPhoneAccounts > 0 -> ANDROID
            hfp -> HFP
            vendor?.dial != null -> VENDOR
            else -> NONE
        }
    }
}

/** Herkent de schermen van de Bluetooth-app van de fabrikant aan de activity-namen. */
object VendorBt {
    data class Screens(
        val pkg: String,
        val dial: String? = null,
        val contacts: String? = null,
        val recents: String? = null,
        val devices: String? = null,
        val music: String? = null,
    )

    /** Bekende pakketten, op volgorde van voorkeur. Junsun/TS heeft alles in com.ts.MainUI. */
    val knownPackages = listOf("com.autochips.bluetooth", "com.ts.MainUI", "com.ts.bt", "com.syu.bt", "com.microntek.bluetooth", "com.tw.bt", "com.hzbhd.bt", "com.goodocom.gocsdk")

    fun detect(pkg: String, activities: List<String>): Screens? {
        val btPackage = pkg.lowercase().let { it.endsWith(".bt") || it.contains("bluetooth") || it.contains("gocsdk") }
        val bt = activities.filter { a ->
            val l = a.lowercase()
            (btPackage || l.contains(".bt.") || l.contains("bluetooth")) &&
                !(l.contains("incall") || l.contains("calling") || l.contains("talk"))
        }
        if (bt.isEmpty()) return null
        fun simple(a: String) = a.substringAfterLast('.').lowercase()
        fun find(vararg words: String) = bt.firstOrNull { a -> words.any { simple(a).contains(it) } }

        val music = find("music", "avstate", "a2dp", "audio")
        val recents = find("calllog", "record", "history", "recent")
        val contacts = find("contact", "phonebook", "book")
        val devices = find("connect", "device", "pair")
        val dial = find("dial", "keypad", "keyboard")
            ?: bt.filter { it !in setOf(music, recents, contacts, devices) }.minByOrNull { it.length }
        return Screens(pkg, dial, contacts, recents, devices, music)
    }
}

data class CallEntry(
    val number: String,
    val name: String?,
    val type: Type,
    val timeMs: Long,
    val durationSec: Long,
) {
    enum class Type { INCOMING, OUTGOING, MISSED, REJECTED }
}

data class CallGroup(
    val title: String,
    val number: String,
    val type: CallEntry.Type,
    val count: Int,
    val timeMs: Long,
    val section: String,
    val known: Boolean,
)

object RecentCalls {
    fun group(calls: List<CallEntry>, nowMs: Long, tz: TimeZone = TimeZone.getDefault()): List<CallGroup> {
        val out = mutableListOf<CallGroup>()
        for (c in calls.sortedByDescending { it.timeMs }) {
            val section = section(c.timeMs, nowMs, tz)
            val last = out.lastOrNull()
            if (last != null && last.section == section && PhoneNumbers.same(last.number, c.number)) {
                out[out.lastIndex] = last.copy(count = last.count + 1)
            } else {
                out += CallGroup(
                    title = c.name?.takeIf { it.isNotBlank() } ?: PhoneNumbers.format(c.number),
                    number = c.number, type = c.type, count = 1, timeMs = c.timeMs, section = section,
                    known = !c.name.isNullOrBlank(),
                )
            }
        }
        return out
    }

    private fun dayIndex(ms: Long, tz: TimeZone): Long = (ms + tz.getOffset(ms)) / 86_400_000L

    fun section(ms: Long, nowMs: Long, tz: TimeZone): String = when (dayIndex(nowMs, tz) - dayIndex(ms, tz)) {
        0L -> "Vandaag"
        1L -> "Gisteren"
        else -> "Eerder"
    }

}

object CallClock {
    fun format(sec: Long): String {
        val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
}

/** Statussen van BluetoothHeadsetClientCall (AOSP) naar de Carro-UI. */
object HfpCallState {
    fun toUi(state: Int): CallUi.State = when (state) {
        0 -> CallUi.State.ACTIVE
        1, 6 -> CallUi.State.HOLDING
        2, 3 -> CallUi.State.DIALING
        4, 5 -> CallUi.State.RINGING
        else -> CallUi.State.ENDED
    }
}
