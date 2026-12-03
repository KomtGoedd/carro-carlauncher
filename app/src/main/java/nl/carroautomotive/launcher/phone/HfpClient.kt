package nl.carroautomotive.launcher.phone

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Parcelable
import android.util.Log
import androidx.core.content.ContextCompat
import java.lang.reflect.Method

/**
 * Directe aansturing van de Bluetooth-belfunctie van Android (HFP-client, 'BluetoothHeadsetClient').
 *
 * Junsun MT8163-units hebben géén Android-telefoondienst (Telecom), dus een standaard telefoon-app
 * krijgt geen gesprekken. De HFP-client draait wel (com.android.bluetooth); de fabrieksapp
 * (com.hcn.bluetoothservice) gebruikt hem ook. Deze API is verborgen ('@hide'); op Android 9 is hij
 * via 'meta-reflectie' bereikbaar en vraagt hij alleen de gewone BLUETOOTH-permissie.
 */
class HfpClient(private val context: Context) {

    @Volatile private var proxy: BluetoothProfile? = null
    private val adapter get() = context.getSystemService(BluetoothManager::class.java)?.adapter

    val available: Boolean get() = proxy != null

    /** Verbind met de HFP-client van Android. [onReady] wordt aangeroepen zodra hij klaarstaat. */
    @SuppressLint("MissingPermission")
    fun connect(onReady: () -> Unit = {}) {
        if (proxy != null) return onReady()
        runCatching {
            adapter?.getProfileProxy(context, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, p: BluetoothProfile) { proxy = p; onReady() }
                override fun onServiceDisconnected(profile: Int) { proxy = null }
            }, HEADSET_CLIENT)
        }.onFailure { Log.w(TAG, "geen HFP-client", it) }
    }

    /** De telefoon die nu voor bellen verbonden is. */
    @SuppressLint("MissingPermission")
    fun device(): BluetoothDevice? = runCatching { proxy?.connectedDevices?.firstOrNull() }.getOrNull()

    fun dial(number: String): Boolean {
        val d = device() ?: return false
        return call("dial", arrayOf(BluetoothDevice::class.java, String::class.java), d, number) != null
    }

    fun accept(): Boolean = device()?.let { call("acceptCall", arrayOf(BluetoothDevice::class.java, Int::class.javaPrimitiveType!!), it, 0) == true } ?: false
    fun reject(): Boolean = device()?.let { call("rejectCall", arrayOf(BluetoothDevice::class.java), it) == true } ?: false
    fun hold(): Boolean = device()?.let { call("holdCall", arrayOf(BluetoothDevice::class.java), it) == true } ?: false
    fun dtmf(digit: Char): Boolean = device()?.let { call("sendDTMF", arrayOf(BluetoothDevice::class.java, Byte::class.javaPrimitiveType!!), it, digit.code.toByte()) == true } ?: false

    /** Ophangen; [native] is het BluetoothHeadsetClientCall-object (of null: dan alle gesprekken). */
    fun terminate(native: Any?): Boolean {
        val d = device() ?: return false
        val callCls = runCatching { Class.forName(CALL_CLASS) }.getOrNull() ?: return false
        return call("terminateCall", arrayOf(BluetoothDevice::class.java, callCls), d, native) == true
    }

    /** Geluid via de auto (SCO aan) of privé via de telefoon (SCO uit). */
    fun setAudioInCar(inCar: Boolean): Boolean {
        val d = device() ?: return false
        return if (inCar) call("connectAudio", arrayOf(BluetoothDevice::class.java), d) == true
        else call("disconnectAudio", arrayOf(BluetoothDevice::class.java), d) == true
    }

    fun setMuted(on: Boolean) {
        runCatching { context.getSystemService(AudioManager::class.java)?.isMicrophoneMute = on }
    }

    /** Huidige gesprekken (na het verbinden van Carro, of bij een gemist signaal). */
    @Suppress("UNCHECKED_CAST")
    fun currentCalls(): List<Any> {
        val d = device() ?: return emptyList()
        return (call("getCurrentCalls", arrayOf(BluetoothDevice::class.java), d) as? List<Any>).orEmpty()
    }

    /** Diagnose: welke verborgen functies bereikbaar zijn. */
    fun probe(): String {
        val p = proxy ?: return "geen HFP-proxy"
        val names = listOf("dial", "acceptCall", "rejectCall", "terminateCall", "holdCall", "sendDTMF", "connectAudio", "disconnectAudio", "getCurrentCalls")
        return names.joinToString { n -> "$n=" + (if (p.javaClass.declaredMethodsViaMeta().any { it.name == n }) "ja" else "nee") } +
            " · verbonden=${device() != null} · gesprekken=${runCatching { currentCalls().size }.getOrDefault(-1)}"
    }

    // ------------------------------------------------------------------ reflectie

    private fun call(name: String, types: Array<Class<*>>, vararg args: Any?): Any? {
        val p = proxy ?: return null
        return runCatching { hidden(p.javaClass, name, types).invoke(p, *args) }
            .onFailure { Log.w(TAG, "$name mislukt", it) }
            .getOrNull()
    }

    companion object {
        const val TAG = "CarroHfp"
        const val HEADSET_CLIENT = 16
        const val CALL_CLASS = "android.bluetooth.BluetoothHeadsetClientCall"
        const val ACTION_CALL_CHANGED = "android.bluetooth.headsetclient.profile.action.AG_CALL_CHANGED"
        const val ACTION_CONNECTION = "android.bluetooth.headsetclient.profile.action.CONNECTION_STATE_CHANGED"
        const val ACTION_AUDIO = "android.bluetooth.headsetclient.profile.action.AUDIO_STATE_CHANGED"
        const val EXTRA_CALL = "android.bluetooth.headsetclient.extra.CALL"

        private val getDeclaredMethod: Method by lazy {
            Class::class.java.getDeclaredMethod("getDeclaredMethod", String::class.java, arrayOf<Class<*>>()::class.java)
        }
        private val getDeclaredMethods: Method by lazy { Class::class.java.getDeclaredMethod("getDeclaredMethods") }

        /** 'Meta-reflectie': de aanroep komt van java.lang.Class zelf, dus Android 9 blokkeert hem niet. */
        fun hidden(cls: Class<*>, name: String, types: Array<Class<*>>): Method =
            (getDeclaredMethod.invoke(cls, name, types) as Method).apply { isAccessible = true }

        @Suppress("UNCHECKED_CAST")
        fun Class<*>.declaredMethodsViaMeta(): List<Method> =
            runCatching { (getDeclaredMethods.invoke(this) as Array<Method>).toList() }.getOrDefault(emptyList())

        private fun getter(o: Any, name: String): Any? = runCatching { hidden(o.javaClass, name, emptyArray()).invoke(o) }.getOrNull()

        /** BluetoothHeadsetClientCall → Carro-gesprek. */
        fun toUi(native: Any, nameLookup: (String) -> String?): CallUi {
            val id = (getter(native, "getId") as? Int) ?: 0
            val number = (getter(native, "getNumber") as? String).orEmpty()
            val state = HfpCallState.toUi((getter(native, "getState") as? Int) ?: 7)
            return CallUi(
                id = 10_000 + id, number = number, name = runCatching { nameLookup(number) }.getOrNull(),
                state = state, connectedAt = 0L, canHold = true,
            )
        }

        fun callFrom(intent: Intent): Any? = runCatching {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra<Parcelable>(EXTRA_CALL)
        }.getOrNull()

        /** Luistert naar gespreks-signalen van de HFP-client (systeembroadcasts, alleen met BLUETOOTH-permissie). */
        fun register(context: Context, onCall: (Any) -> Unit, onConnection: () -> Unit) {
            val r = object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) {
                    when (i.action) {
                        ACTION_CALL_CHANGED -> callFrom(i)?.let(onCall)
                        else -> onConnection()
                    }
                }
            }
            val f = IntentFilter().apply { addAction(ACTION_CALL_CHANGED); addAction(ACTION_CONNECTION); addAction(ACTION_AUDIO) }
            ContextCompat.registerReceiver(context, r, f, ContextCompat.RECEIVER_EXPORTED)
        }
    }
}
