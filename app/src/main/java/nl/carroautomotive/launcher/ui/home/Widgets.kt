package nl.carroautomotive.launcher.ui.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.graphics.vector.ImageVector

/** Widgets die op de drie plekken van het startscherm kunnen staan. */
enum class HomeWidget(val id: String, val title: String, val description: String, val icon: ImageVector) {
    CLOCK("clock", "Klok & snelheid", "Tijd, snelheid en rijrichting", Icons.Rounded.AccessTime),
    NAVIGATION("navigation", "Navigatie", "Kaart en de volgende afslag", Icons.Rounded.Navigation),
    MEDIA("media", "Muziek", "Nu speelt, met hoes en bediening", Icons.Rounded.MusicNote),
    SPEEDOMETER("speedometer", "Snelheidsmeter", "Grote snelheid en kompas", Icons.Rounded.Speed),
    FAVORITES("favorites", "Favorieten", "Met één tik bellen", Icons.Rounded.Star),
    QUICK("quick", "Snelinstellingen", "Volume, helderheid, wifi, Bluetooth, scherm uit", Icons.Rounded.Tune),
}

object WidgetLayout {
    const val SLOTS = 3
    val defaults = listOf(HomeWidget.CLOCK, HomeWidget.NAVIGATION, HomeWidget.MEDIA)

    fun parse(raw: String?): List<HomeWidget> {
        val ids = raw?.split(',').orEmpty()
        return List(SLOTS) { i -> HomeWidget.entries.firstOrNull { it.id == ids.getOrNull(i)?.trim() } ?: defaults[i] }
    }

    fun format(list: List<HomeWidget>) = list.joinToString(",") { it.id }

    fun replace(list: List<HomeWidget>, slot: Int, w: HomeWidget) = list.mapIndexed { i, x -> if (i == slot) w else x }
}

object QuickMath {
    fun step(current: Int, max: Int, up: Boolean) = (current + if (up) 1 else -1).coerceIn(0, max)

    /** Helderheid 0–255 in stappen van 10%, nooit lager dan 10 (scherm blijft afleesbaar). */
    fun brightness(current: Int, up: Boolean) = (current + if (up) 25 else -25).coerceIn(10, 255).let { if (!up && current - 25 < 10) 10 else it }
}
