package nl.carroautomotive.launcher.carplay

import android.app.ActivityManager
import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import nl.carroautomotive.launcher.system.RootShell

/**
 * Phone Link pauzeren: ZLink/CPLink blijft anders steeds draadloos CarPlay proberen en neemt daarbij
 * de wifi van de headunit over, waardoor YouTube e.d. geen internet hebben. Gepauzeerd stopt Carro
 * de app en houdt de wifi aan; hervatten start hem weer. Bellen en muziek via Bluetooth blijven werken.
 */
class PhoneLinkController(private val context: Context) {

    private val sp = context.getSharedPreferences("carro_phonelink", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _paused = MutableStateFlow(sp.getBoolean("paused", false))
    val paused: StateFlow<Boolean> = _paused.asStateFlow()
    private var watchdog: Job? = null

    init { if (_paused.value) startWatchdog() }

    fun pause(pkg: String?) {
        _paused.value = true
        sp.edit().putBoolean("paused", true).putString("pkg", pkg).apply()
        startWatchdog()
    }

    fun resume() {
        _paused.value = false
        sp.edit().putBoolean("paused", false).apply()
        watchdog?.cancel()
        val pkg = sp.getString("pkg", null) ?: return
        scope.launch { if (RootShell.isRootAvailable()) RootShell.run(listOf("pm enable $pkg")) }
    }

    /** Zolang gepauzeerd: app stoppen en wifi aanhouden (ZLink start zichzelf soms opnieuw). */
    private fun startWatchdog() {
        watchdog?.cancel()
        watchdog = scope.launch {
            val pkg = sp.getString("pkg", null)
            if (pkg != null && RootShell.isRootAvailable()) {
                // Met root: netjes uitschakelen tot hervatten
                RootShell.run(listOf("am force-stop $pkg", "pm disable-user --user 0 $pkg"))
            }
            while (isActive && _paused.value) {
                if (pkg != null) runCatching { context.getSystemService(ActivityManager::class.java)?.killBackgroundProcesses(pkg) }
                ensureWifi()
                delay(10_000)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun ensureWifi() {
        runCatching {
            val wm = context.applicationContext.getSystemService(WifiManager::class.java) ?: return
            if (!wm.isWifiEnabled) {
                // Werkt op Android 9 (deze headunits); op Android 10+ alleen nog via het instellingenpaneel
                val ok = wm.setWifiEnabled(true)
                Log.i("CarroPhoneLink", "wifi weer aan: $ok")
            }
        }
    }
}
