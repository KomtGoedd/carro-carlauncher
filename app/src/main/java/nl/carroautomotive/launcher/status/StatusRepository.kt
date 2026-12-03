package nl.carroautomotive.launcher.status

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class DeviceStatus(
    val bluetoothOn: Boolean = false,
    val bluetoothConnected: Boolean = false,
    val network: Net = Net.NONE,
) {
    enum class Net { NONE, WIFI, CELLULAR, OTHER }
}

/** Bluetooth- en netwerkstatus voor de statusbalk. Alle aanroepen zijn defensief: ROM's verschillen. */
class StatusRepository(private val context: Context) {

    private val _status = MutableStateFlow(DeviceStatus())
    val status: StateFlow<DeviceStatus> = _status.asStateFlow()

    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val bt: BluetoothAdapter? = context.getSystemService(BluetoothManager::class.java)?.adapter

    private val btReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = updateBluetooth()
    }

    private val netCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            val net = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> DeviceStatus.Net.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> DeviceStatus.Net.CELLULAR
                else -> DeviceStatus.Net.OTHER
            }
            _status.value = _status.value.copy(network = net)
        }
        override fun onLost(network: Network) {
            _status.value = _status.value.copy(network = DeviceStatus.Net.NONE)
        }
    }

    init {
        runCatching {
            context.registerReceiver(
                btReceiver,
                IntentFilter().apply {
                    addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                    addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
                },
            )
        }
        runCatching { cm?.registerDefaultNetworkCallback(netCallback) }
        updateBluetooth()
    }

    @Suppress("MissingPermission")
    private fun updateBluetooth() {
        val on = runCatching { bt?.isEnabled == true }.getOrDefault(false)
        val connected = on && runCatching {
            listOf(BluetoothProfile.HEADSET, BluetoothProfile.A2DP).any { bt?.getProfileConnectionState(it) == BluetoothProfile.STATE_CONNECTED }
        }.getOrDefault(false)
        _status.value = _status.value.copy(bluetoothOn = on, bluetoothConnected = connected)
    }
}
