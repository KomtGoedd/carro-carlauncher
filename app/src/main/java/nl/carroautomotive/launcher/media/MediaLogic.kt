package nl.carroautomotive.launcher.media

import java.net.URLEncoder

/** Bluetooth (AVRCP) levert titel/artiest wisselend aan; dit maakt er altijd artiest + titel van. */
object TrackText {
    fun split(title: String, artist: String): Pair<String, String> {
        val t = title.trim(); val a = artist.trim()
        if (a.isEmpty() && " - " in t) {
            val (x, y) = t.split(" - ", limit = 2)
            return x.trim() to y.trim()
        }
        return a to t
    }
}

object MediaSource {
    private val bt = setOf("com.android.bluetooth", "com.ts.MainUI", "com.syu.bt", "com.microntek.bluetooth", "com.tw.bt", "com.hzbhd.bt", "com.goodocom.gocsdk")
    fun isBluetooth(pkg: String) = pkg in bt || pkg.lowercase().let { it.contains("bluetooth") || it.endsWith(".bt") }

    /** CarPlay/Android Auto-ontvanger (ZLink, CPLink, …) — dezelfde herkenning als de Phone Link-tegel. */
    fun isProjection(pkg: String) =
        nl.carroautomotive.launcher.carplay.PhoneProjection.candidates(listOf(pkg to "")).isNotEmpty()

    /** Label voor de bron van wat er speelt. [phoneIsIphone] null = onbekend (bijv. draadloos verbonden). */
    fun label(projection: Boolean, bluetooth: Boolean, phoneIsIphone: Boolean?, appLabel: String?) = when {
        projection -> when (phoneIsIphone) { true -> "CarPlay"; false -> "Android Auto"; null -> "CarPlay / Android Auto" }
        bluetooth -> "Bluetooth"
        else -> appLabel ?: "Muziek-app"
    }
}

/** Ontbrekende hoes (vaak bij Bluetooth) online opzoeken via de iTunes Search API (geen sleutel nodig). */
object CoverSearch {
    fun url(artist: String, title: String): String? {
        val q = listOf(artist, title).filter { it.isNotBlank() }.joinToString(" ").trim()
        if (title.isBlank() || q.isEmpty()) return null
        return "https://itunes.apple.com/search?term=${URLEncoder.encode(q, "UTF-8")}&entity=song&limit=1&country=NL"
    }

    private val art = Regex("\"artworkUrl100\"\\s*:\\s*\"([^\"]+)\"")
    fun parse(json: String): String? = art.find(json)?.groupValues?.get(1)
        ?.takeIf { it.startsWith("https://") }
        ?.replace("100x100bb", "600x600bb")
}

/** Muziek vanzelf weer starten als de auto start, tenzij de bestuurder zelf op pauze drukte. */
object AutoResume {
    const val MIN_INTERVAL_MS = 120_000L
    fun shouldResume(enabled: Boolean, userPaused: Boolean, isPlaying: Boolean, lastAttemptAt: Long, now: Long) =
        enabled && !userPaused && !isPlaying && now - lastAttemptAt > MIN_INTERVAL_MS
}
