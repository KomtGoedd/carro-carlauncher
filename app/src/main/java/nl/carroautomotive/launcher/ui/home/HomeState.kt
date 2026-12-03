package nl.carroautomotive.launcher.ui.home

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import nl.carroautomotive.launcher.apps.AppEntry
import nl.carroautomotive.launcher.carplay.PhoneProjection
import nl.carroautomotive.launcher.drive.DriveInfo
import nl.carroautomotive.launcher.media.NowPlaying
import nl.carroautomotive.launcher.status.DeviceStatus

@Immutable
data class DockItem(
    val title: String,
    val fallbackIcon: ImageVector,
    val app: AppEntry?,
)

@Immutable
data class Clock(val time: String, val date: String, val greeting: String)

/** CarPlay/Android Auto via ZLink, CPLink of een andere ontvanger-app. */
@Immutable
data class CarPlayUi(
    val app: AppEntry?,
    val phone: PhoneProjection.Phone?,
    /** Phone Link gepauzeerd: wifi vrij voor internet (YouTube e.d.). */
    val paused: Boolean = false,
    /** Draadloos verbonden via ZLink (geen USB-signaal), afgeleid uit meldingen/mediasessie. */
    val linked: Boolean = false,
)

@Immutable
data class HomeUiState(
    val clock: Clock,
    val drive: DriveInfo,
    val nowPlaying: NowPlaying?,
    val mediaAccess: Boolean,
    val navApp: AppEntry?,
    val musicApp: AppEntry?,
    val dock: List<DockItem>,
    val status: DeviceStatus,
    val carPlay: CarPlayUi = CarPlayUi(null, null),
    /** Lopende navigatie (afslag, afstand, aankomst) uit Maps/Waze; null = niet aan het navigeren. */
    val nav: nl.carroautomotive.launcher.nav.NavUi? = null,
    val widgets: List<HomeWidget> = WidgetLayout.defaults,
    val favorites: List<nl.carroautomotive.launcher.phone.Contact> = emptyList(),
    val quick: nl.carroautomotive.launcher.system.QuickState = nl.carroautomotive.launcher.system.QuickState(),
)

/** Alle acties vanaf het startscherm. Elke actie bestaat ook in Instellingen (geen verborgen functies). */
interface HomeActions {
    fun openNavigation()
    fun openMusic()
    fun openPhone()
    fun playPause()
    fun next()
    fun previous()
    fun openDock(index: Int)
    fun editDock(index: Int)
    fun openApps()
    fun openSettings()
    fun grantMediaAccess()
    fun grantLocation()
    fun openCarPlay()
    fun togglePhoneLink() {}
    fun openBluetooth() {}
    /** Lang indrukken op een widget: kies wat er op deze plek staat. */
    fun editWidget(slot: Int) {}
    fun callNumber(number: String) {}
    fun volume(up: Boolean) {}
    fun brightness(up: Boolean) {}
    fun toggleWifi() {}
    fun toggleBluetooth() {}
    fun screenOff() {}
    /** Lang indrukken op een kaart: kies een andere app voor deze plek. */
    fun customize(role: nl.carroautomotive.launcher.apps.DefaultApps.Role)

    companion object {
        val None = object : HomeActions {
            override fun openNavigation() = Unit
            override fun openMusic() = Unit
            override fun openPhone() = Unit
            override fun playPause() = Unit
            override fun next() = Unit
            override fun previous() = Unit
            override fun openDock(index: Int) = Unit
            override fun editDock(index: Int) = Unit
            override fun openApps() = Unit
            override fun openSettings() = Unit
            override fun grantMediaAccess() = Unit
            override fun grantLocation() = Unit
            override fun openCarPlay() = Unit
            override fun customize(role: nl.carroautomotive.launcher.apps.DefaultApps.Role) = Unit
        }
    }
}
