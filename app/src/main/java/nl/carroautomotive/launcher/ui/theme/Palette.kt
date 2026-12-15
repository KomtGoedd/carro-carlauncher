package nl.carroautomotive.launcher.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Een kleurthema. Achtergronden blijven diep zwart; alleen de accentkleur wisselt. */
data class Palette(
    val id: String,
    val name: String,
    val accent: Int,
    val light: Int,
    val dark: Int,
    /** Leesbare variant van het accent voor kleine tekst op zwart. */
    val onDark: Int,
)

object Palettes {
    val default = Palette("carro", "Carro", 0xFFE50000.toInt(), 0xFFFF1A1A.toInt(), 0xFF990000.toInt(), 0xFFFF5C5C.toInt())
    val all = listOf(
        default,
        Palette("oceaan", "Oceaan", 0xFF1E7BE5.toInt(), 0xFF3B9BFF.toInt(), 0xFF0B4A99.toInt(), 0xFF6CB4FF.toInt()),
        Palette("smaragd", "Smaragd", 0xFF0EA968.toInt(), 0xFF22D387.toInt(), 0xFF07683F.toInt(), 0xFF4ADE9B.toInt()),
        Palette("amber", "Amber", 0xFFF08A00.toInt(), 0xFFFFA62B.toInt(), 0xFFA35A00.toInt(), 0xFFFFB75C.toInt()),
        Palette("violet", "Violet", 0xFF8B3DF0.toInt(), 0xFFA66BFF.toInt(), 0xFF5520A3.toInt(), 0xFFB98CFF.toInt()),
        Palette("roze", "Roze", 0xFFE91E78.toInt(), 0xFFFF4D97.toInt(), 0xFF9E0F50.toInt(), 0xFFFF7AB2.toInt()),
        Palette("zilver", "Zilver", 0xFF6B7684.toInt(), 0xFF9AA5B4.toInt(), 0xFF3C444F.toInt(), 0xFFB7C0CC.toInt()),
    )
    fun byId(id: String?) = all.firstOrNull { it.id == id } ?: default
}

enum class Zoom(val label: String, val factor: Float) {
    SMALL("Klein", 1.0f), NORMAL("Normaal", 1.12f), LARGE("Groot", 1.25f), XL("Extra groot", 1.4f);

    companion object {
        val steps = entries.toList()
        fun clamp(z: Float) = z.coerceIn(SMALL.factor, XL.factor)

        /** Kleine schermen (bijv. 7 inch 1024x600) krijgen standaard 'Groot', zodat tekst goed leesbaar is. */
        fun auto(widthPx: Int, heightPx: Int): Float =
            if (DesignScale.factor(widthPx, heightPx, 1f) < 0.9f) LARGE.factor else SMALL.factor
    }
}

/** Weergave-instellingen die direct in de hele app doorwerken (alle schermen lezen deze state). */
/** Prestatiemodus: op zwakke units (Podofo e.d.) minder zware effecten voor een vloeiend beeld. */
enum class Perf(
    val label: String,
    val motion: Float,
    val blur: Boolean,
    val decorative: Boolean,
    /**
     * Doorlopende sier-animaties (lopende route, pulserende stippen, equalizer). Zo'n lus vraagt
     * élk frame een nieuwe tekening aan; op een zwakke GPU (PowerVR GE8300 op Podofo) kost één
     * frame 150 ms+, dus de launcher wordt dan in zijn geheel traag. Alleen in 'Vol'.
     */
    val ambient: Boolean,
) {
    FULL("Vol", 1f, true, true, true),        // alles aan
    SMOOTH("Soepel", 0.6f, false, true, false), // snellere animaties, geen blur, geen doorlopende lussen
    FAST("Snelst", 0f, false, false, false);    // geen sierlijke animaties, geen blur

    companion object {
        fun byId(id: String?) = entries.firstOrNull { it.name == id } ?: FULL
        /** Weinig geheugen of weinig cores → standaard 'Soepel'. */
        fun auto(totalRamMb: Long, cores: Int) = if (totalRamMb in 1..2600 || cores in 1..4) SMOOTH else FULL
    }
}

object UiPrefs {
    var zoom by mutableFloatStateOf(1f)
    var palette by mutableStateOf(Palettes.default)
    /** Lichte achtergrond i.p.v. donker. */
    var light by mutableStateOf(false)
    var perf by mutableStateOf(Perf.FULL)

    /** Animatieduur geschaald naar de prestatiemodus (0 = direct, geen animatie). */
    fun dur(ms: Int): Int = (ms * perf.motion).toInt()
}
