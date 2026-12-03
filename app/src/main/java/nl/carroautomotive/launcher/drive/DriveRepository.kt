package nl.carroautomotive.launcher.drive

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

@Immutable
data class DriveInfo(
    val speedKmh: Int? = null,
    val headingDeg: Float? = null,
    val hasFix: Boolean = false,
    val permission: Boolean = false,
) {
    val compass: String?
        get() = headingDeg?.let { compassPoint(it) }

    companion object {
        private val points = listOf("N", "NO", "O", "ZO", "Z", "ZW", "W", "NW")
        fun compassPoint(deg: Float): String = points[(((deg % 360 + 360) % 360 + 22.5f) / 45f).toInt() % 8]
    }
}

/** GPS-snelheid en rijrichting voor de rij-kaart. */
class DriveRepository(private val context: Context) : LocationListener {

    private val lm = context.getSystemService(LocationManager::class.java)
    private val _info = MutableStateFlow(DriveInfo(permission = hasPermission()))
    val info: StateFlow<DriveInfo> = _info.asStateFlow()
    private var running = false

    fun hasPermission() = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start() {
        val perm = hasPermission()
        _info.value = _info.value.copy(permission = perm)
        if (!perm || running || lm == null) return
        runCatching {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper())
                running = true
            }
        }
    }

    fun stop() {
        if (running) runCatching { lm?.removeUpdates(this) }
        running = false
    }

    override fun onLocationChanged(location: Location) {
        val speed = if (location.hasSpeed()) (location.speed * 3.6f).roundToInt().let { if (it < 3) 0 else it } else null
        val heading = if (location.hasBearing() && (speed ?: 0) > 3) location.bearing else _info.value.headingDeg
        _info.value = DriveInfo(speed, heading, hasFix = true, permission = true)
    }

    @Deprecated("Vereist door oudere API-niveaus")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    override fun onProviderEnabled(provider: String) = Unit
    override fun onProviderDisabled(provider: String) {
        _info.value = _info.value.copy(hasFix = false, speedKmh = null)
    }
}
