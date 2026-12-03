package nl.carroautomotive.launcher.nav

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class NavUi(val info: NavInfo, val icon: ImageBitmap?)

/** Lopende navigatie, gevuld vanuit de navigatie-melding (via de meldingstoegang die Carro al heeft). */
object NavState {
    private val _nav = MutableStateFlow<NavUi?>(null)
    val nav: StateFlow<NavUi?> = _nav.asStateFlow()
    private var key: String? = null

    val navPackages = setOf(
        "com.google.android.apps.maps", "com.waze", "com.here.app.maps", "com.sygic.aura",
        "com.tomtom.gplay.navapp", "net.osmand", "net.osmand.plus", "com.mapfactor.navigator",
    )

    fun posted(k: String, ui: NavUi) { key = k; _nav.value = ui }
    fun removed(k: String) { if (k == key) { key = null; _nav.value = null } }
}
