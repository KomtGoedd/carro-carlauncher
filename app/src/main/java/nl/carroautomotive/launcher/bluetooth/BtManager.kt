package nl.carroautomotive.launcher.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nl.carroautomotive.launcher.phone.HfpClient

@Immutable
data class BtState(
    val supported: Boolean = true,
    val enabled: Boolean = false,
    val unitName: String = "",
    val discovering: Boolean = false,
    val paired: List<BtDev> = emptyList(),
    val found: List<BtDev> = emptyList(),
)

/**
 * Bluetooth-beheer zonder de fabrieksapp: aan/uit, zoeken, koppelen, verbinden (bellen + muziek),
 * verbreken en verwijderen. De headunit is hier de 'auto'-kant: HFP-client (bellen) en A2DP-sink (muziek).
 * Verbinden/verwijderen zijn verborgen Android-functies; op Android 9 via meta-reflectie bereikbaar.
 */
@SuppressLint("MissingPermission")
class BtManager(private val context: Context) {

    private val adapter: BluetoothAdapter? get() = context.getSystemService(BluetoothManager::class.java)?.adapter
    private val proxies = HashMap<Int, BluetoothProfile>()
    private val found = LinkedHashMap<String, BluetoothDevice>()
    private val _state = MutableStateFlow(BtState(supported = adapter != null))
    val state: StateFlow<BtState> = _state.asStateFlow()
    private var started = false

    fun start() {
        if (started) return refresh()
        started = true
        val a = adapter ?: return
        listOf(HEADSET_CLIENT, A2DP_SINK).forEach { id ->
            runCatching {
                a.getProfileProxy(context, object : BluetoothProfile.ServiceListener {
                    override fun onServiceConnected(p: Int, proxy: BluetoothProfile) { proxies[p] = proxy; refresh() }
                    override fun onServiceDisconnected(p: Int) { proxies.remove(p) }
                }, id)
            }
        }
        val f = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_NAME_CHANGED)
            addAction(HfpClient.ACTION_CONNECTION)
            addAction(ACTION_A2DP_SINK_CONNECTION)
        }
        ContextCompat.registerReceiver(context, object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                if (i.action == BluetoothDevice.ACTION_FOUND) {
                    @Suppress("DEPRECATION")
                    i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)?.let { d -> found[d.address] = d }
                }
                refresh()
            }
        }, f, ContextCompat.RECEIVER_EXPORTED)
        refresh()
    }

    fun refresh() {
        val a = adapter ?: return
        runCatching {
            val bonded = a.bondedDevices.orEmpty()
            val bondedAddrs = bonded.map { it.address }.toSet()
            _state.value = BtState(
                supported = true,
                enabled = a.isEnabled,
                unitName = a.name.orEmpty(),
                discovering = a.isDiscovering,
                paired = BtDev.sorted(bonded.map { toDev(it) }),
                found = found.values.filter { it.address !in bondedAddrs || it.bondState == BluetoothDevice.BOND_BONDING }
                    .map { toDev(it) }.sortedBy { it.displayName.lowercase() },
            )
        }.onFailure { Log.w(TAG, "refresh", it) }
    }

    private fun toDev(d: BluetoothDevice) = BtDev(
        address = d.address,
        name = runCatching { d.name }.getOrNull(),
        kind = when (d.bluetoothClass?.majorDeviceClass) {
            BluetoothClass.Device.Major.PHONE -> BtDev.Kind.PHONE
            BluetoothClass.Device.Major.AUDIO_VIDEO -> BtDev.Kind.AUDIO
            BluetoothClass.Device.Major.COMPUTER -> BtDev.Kind.COMPUTER
            else -> BtDev.Kind.OTHER
        },
        bonded = d.bondState == BluetoothDevice.BOND_BONDED,
        calls = connected(HEADSET_CLIENT, d),
        audio = connected(A2DP_SINK, d),
        bonding = d.bondState == BluetoothDevice.BOND_BONDING,
    )

    private fun connected(profile: Int, d: BluetoothDevice) =
        runCatching { proxies[profile]?.getConnectionState(d) == BluetoothProfile.STATE_CONNECTED }.getOrDefault(false)

    private fun device(address: String) = runCatching { adapter?.getRemoteDevice(address) }.getOrNull()

    // ------------------------------------------------------------------ acties

    fun setEnabled(on: Boolean) {
        @Suppress("DEPRECATION")
        runCatching { if (on) adapter?.enable() else adapter?.disable() }
        refresh()
    }

    fun scan() {
        val a = adapter ?: return
        found.clear()
        runCatching { if (a.isDiscovering) a.cancelDiscovery(); a.startDiscovery() }
        refresh()
    }

    fun stopScan() { runCatching { adapter?.cancelDiscovery() }; refresh() }

    /** Koppelen; Android (of de telefoon) vraagt daarna om de pincode te bevestigen. */
    fun pair(address: String) {
        runCatching { adapter?.cancelDiscovery() }
        runCatching { device(address)?.createBond() }
        refresh()
    }

    /** Verbinden voor bellen én muziek. */
    fun connect(address: String): Boolean {
        val d = device(address) ?: return false
        val ok = listOf(HEADSET_CLIENT, A2DP_SINK).map { invoke(it, "connect", d) }
        refresh()
        return ok.any { it }
    }

    fun disconnect(address: String): Boolean {
        val d = device(address) ?: return false
        val ok = listOf(HEADSET_CLIENT, A2DP_SINK).map { invoke(it, "disconnect", d) }
        refresh()
        return ok.any { it }
    }

    /** Ontkoppelen (vergeten). */
    fun remove(address: String): Boolean {
        val d = device(address) ?: return false
        disconnect(address)
        val ok = runCatching { HfpClient.hidden(BluetoothDevice::class.java, "removeBond", emptyArray()).invoke(d) == true }
            .onFailure { Log.w(TAG, "removeBond", it) }.getOrDefault(false)
        refresh()
        return ok
    }

    /** Vraag Android om de headunit 2 minuten zichtbaar te maken voor een nieuwe telefoon. */
    fun discoverableIntent(): Intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
        .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun invoke(profile: Int, name: String, d: BluetoothDevice): Boolean {
        val p = proxies[profile] ?: return false
        return runCatching { HfpClient.hidden(p.javaClass, name, arrayOf(BluetoothDevice::class.java)).invoke(p, d) == true }
            .onFailure { Log.w(TAG, "$name($profile)", it) }.getOrDefault(false)
    }

    companion object {
        private const val TAG = "CarroBt"
        const val HEADSET_CLIENT = 16
        const val A2DP_SINK = 11
        const val ACTION_A2DP_SINK_CONNECTION = "android.bluetooth.a2dp-sink.profile.action.CONNECTION_STATE_CHANGED"
    }
}
