package nl.carroautomotive.launcher.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nl.carroautomotive.launcher.ui.home.QuickMath

@Immutable
data class QuickState(
    val volume: Int = 0,
    val volumeMax: Int = 15,
    val brightness: Int = 128,
    val wifiOn: Boolean = false,
    val btOn: Boolean = false,
)

/** Snelinstellingen voor het startscherm: werkt zonder root op Android 9-headunits. */
class QuickSettings(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
    private val _state = MutableStateFlow(QuickState())
    val state: StateFlow<QuickState> = _state.asStateFlow()

    init {
        val r = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) = refresh() }
        ContextCompat.registerReceiver(
            context, r,
            IntentFilter().apply {
                addAction("android.media.VOLUME_CHANGED_ACTION")
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                addAction(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED)
            },
            ContextCompat.RECEIVER_EXPORTED,
        )
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS), false,
                object : ContentObserver(Handler(Looper.getMainLooper())) { override fun onChange(selfChange: Boolean) = refresh() },
            )
        }
        refresh()
    }

    fun refresh() {
        _state.value = QuickState(
            volume = runCatching { audio.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(0),
            volumeMax = runCatching { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(15),
            brightness = runCatching { Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrDefault(128),
            wifiOn = runCatching { wifi?.isWifiEnabled == true }.getOrDefault(false),
            btOn = runCatching { context.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter?.isEnabled == true }.getOrDefault(false),
        )
    }

    fun volume(up: Boolean) {
        runCatching { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0) }
        refresh()
    }

    /** Null = gelukt; anders het scherm waar de gebruiker 'Instellingen wijzigen' moet toestaan. */
    fun brightness(up: Boolean): Intent? {
        if (!Settings.System.canWrite(context)) {
            return Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            val cr = context.contentResolver
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, QuickMath.brightness(_state.value.brightness, up))
        }
        refresh()
        return null
    }

    /** Wifi direct aan/uit, zonder door te sturen naar de wifi-pagina. Null = gelukt (altijd, geen redirect). */
    @Suppress("DEPRECATION")
    fun toggleWifi(): Intent? {
        runCatching { wifi?.let { it.isWifiEnabled = !it.isWifiEnabled } }
        refresh()
        return null
    }

    /** Wifi aanzetten bij opstarten (saved netwerken verbinden dan vanzelf). */
    @Suppress("DEPRECATION")
    fun ensureWifiOn() {
        runCatching { if (wifi?.isWifiEnabled == false) wifi.isWifiEnabled = true }
    }
}
