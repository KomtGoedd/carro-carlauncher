package nl.carroautomotive.launcher.nav

enum class Maneuver {
    LEFT, RIGHT, STRAIGHT, ROUNDABOUT, UTURN, ARRIVE, UNKNOWN;

    companion object {
        fun from(text: String): Maneuver {
            val t = text.lowercase()
            return when {
                listOf("bestemming", "arrive", "aangekomen", "destination").any { it in t } -> ARRIVE
                listOf("rotonde", "roundabout").any { it in t } -> ROUNDABOUT
                listOf("keer", "u-turn", "omkeren").any { it in t } -> UTURN
                listOf("links", "left").any { it in t } -> LEFT
                listOf("rechts", "right").any { it in t } -> RIGHT
                listOf("rechtdoor", "verder", "straight", "continue", "volg", "head").any { it in t } -> STRAIGHT
                else -> UNKNOWN
            }
        }
    }
}

/** Huidige aanwijzing uit de navigatie-melding van Google Maps / Waze / andere navigatie-apps. */
data class NavInfo(
    val pkg: String,
    val distance: String,
    val instruction: String,
    val eta: String?,
    val maneuver: Maneuver,
) {
    companion object {
        private val dist = Regex("^(?:in|over|na)?\\s*(\\d+(?:[.,]\\d+)?\\s?(?:m|km|ft|mi|yd))\\b", RegexOption.IGNORE_CASE)

        fun parse(pkg: String, title: String?, text: String?, subText: String?, isNavigation: Boolean): NavInfo? {
            if (!isNavigation) return null
            val a = title?.trim().orEmpty(); val b = text?.trim().orEmpty()
            val da = dist.find(a); val db = dist.find(b)
            val (distance, instruction) = when {
                da != null -> da.groupValues[1] to b.ifEmpty { a.substring(da.range.last + 1).trim(' ', '·', '-') }
                db != null -> db.groupValues[1] to a
                else -> "" to a.ifEmpty { b }
            }
            if (distance.isEmpty() && instruction.isEmpty()) return null
            return NavInfo(pkg, distance, instruction, subText?.trim()?.takeIf { it.isNotEmpty() }, Maneuver.from(instruction))
        }
    }
}
