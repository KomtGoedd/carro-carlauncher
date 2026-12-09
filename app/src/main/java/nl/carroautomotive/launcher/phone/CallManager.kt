package nl.carroautomotive.launcher.phone

import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Eén lopend of binnenkomend gesprek, zoals de UI het ziet. */
@Immutable
data class CallUi(
    val id: Int,
    val number: String,
    val name: String?,
    val state: State,
    /** Moment (System.currentTimeMillis) waarop het gesprek verbonden werd; 0 = nog niet. */
    val connectedAt: Long,
    val canHold: Boolean,
) {
    enum class State { RINGING, DIALING, ACTIVE, HOLDING, ENDED }

    val title get() = name?.takeIf { it.isNotBlank() }
        ?: number.takeIf { PhoneNumbers.plausible(it) }?.let { PhoneNumbers.format(it) }
        ?: "Onbekend nummer"
}

@Immutable
data class AudioUi(val muted: Boolean = false, val viaPhone: Boolean = false, val canRoute: Boolean = false)

/**
 * Verbindt Android Telecom met de Carro-UI. Gevuld door [CarroInCallService] zodra Carro de
 * standaard telefoon-app is; voor de UI een eenvoudige StateFlow.
 */
object CallManager {
    private val _calls = MutableStateFlow<List<CallUi>>(emptyList())
    val calls: StateFlow<List<CallUi>> = _calls.asStateFlow()

    private val _audio = MutableStateFlow(AudioUi())
    val audio: StateFlow<AudioUi> = _audio.asStateFlow()

    private val live = LinkedHashMap<Int, Call>()
    private var service: InCallService? = null
    private var nextId = 1
    private val ids = HashMap<Call, Int>()
    private val connectedAt = HashMap<Int, Long>()

    // ---- Bluetooth HFP direct (units zonder Telecom)
    var hfp: HfpClient? = null
    private val hfpNative = LinkedHashMap<Int, Any>()
    private val hfpCalls = LinkedHashMap<Int, CallUi>()
    private var hfpMuted = false
    private var hfpViaPhone = false

    /** Signaal van de HFP-client: nieuw, gewijzigd of beëindigd gesprek. Geeft true bij een nieuw gesprek of nieuwe status. */
    fun hfpCallChanged(native: Any): Boolean {
        val ui = HfpClient.toUi(native, nameLookup)
        val isNew = ui.id !in hfpCalls || hfpCalls[ui.id]?.state != ui.state
        if (ui.state == CallUi.State.ENDED) {
            hfpCalls.remove(ui.id); hfpNative.remove(ui.id); connectedAt.remove(ui.id)
            if (hfpCalls.isEmpty()) { hfpMuted = false; hfpViaPhone = false; hfp?.setMuted(false) }
        } else {
            if (ui.state == CallUi.State.ACTIVE && ui.id !in connectedAt) connectedAt[ui.id] = System.currentTimeMillis()
            hfpCalls[ui.id] = ui; hfpNative[ui.id] = native
        }
        publish()
        if (hfpCalls.isNotEmpty()) _audio.value = AudioUi(muted = hfpMuted, viaPhone = hfpViaPhone, canRoute = true)
        return isNew && ui.state != CallUi.State.ENDED
    }

    /** Opnieuw ophalen (bijv. na herstart van Carro tijdens een gesprek). */
    fun hfpResync() {
        val h = hfp ?: return
        val now = h.currentCalls()
        val ids = now.map { HfpClient.toUi(it, nameLookup).id }.toSet()
        hfpCalls.keys.filter { it !in ids }.forEach { hfpCalls.remove(it); hfpNative.remove(it) }
        now.forEach { hfpCallChanged(it) }
        publish()
    }

    private fun isHfp(id: Int) = id in hfpCalls

    /** Namen opzoeken in het telefoonboek (ingesteld door de app). */
    var nameLookup: (String) -> String? = { null }

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) = publish()
        override fun onDetailsChanged(call: Call, details: Call.Details) = publish()
    }

    /** True zodra Android Telecom gesprekken aan Carro geeft (Carro is dan echt de belafhandelaar). */
    @Volatile var telecomBound = false; private set
    internal fun attach(s: InCallService) { service = s; telecomBound = true }
    internal fun detach() { service = null; telecomBound = false; live.clear(); ids.clear(); publish() }

    internal fun added(call: Call) {
        val id = nextId++
        ids[call] = id
        live[id] = call
        call.registerCallback(callback)
        publish()
    }

    internal fun removed(call: Call) {
        call.unregisterCallback(callback)
        ids.remove(call)?.let { live.remove(it); connectedAt.remove(it) }
        publish()
    }

    internal fun audioChanged(state: CallAudioState?) {
        state ?: return
        _audio.value = AudioUi(
            muted = state.isMuted,
            viaPhone = state.route == CallAudioState.ROUTE_EARPIECE,
            canRoute = state.supportedRouteMask and CallAudioState.ROUTE_EARPIECE != 0 &&
                state.supportedRouteMask and (CallAudioState.ROUTE_BLUETOOTH or CallAudioState.ROUTE_SPEAKER or CallAudioState.ROUTE_WIRED_HEADSET) != 0,
        )
    }

    @Suppress("DEPRECATION")
    private fun publish() {
        _calls.value = live.map { (id, call) ->
            val state = when (call.state) {
                Call.STATE_RINGING -> CallUi.State.RINGING
                Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_SELECT_PHONE_ACCOUNT -> CallUi.State.DIALING
                Call.STATE_ACTIVE -> CallUi.State.ACTIVE
                Call.STATE_HOLDING -> CallUi.State.HOLDING
                else -> CallUi.State.ENDED
            }
            if (state == CallUi.State.ACTIVE && id !in connectedAt) {
                connectedAt[id] = call.details?.connectTimeMillis?.takeIf { it > 0 } ?: System.currentTimeMillis()
            }
            val number = call.details?.handle?.schemeSpecificPart.orEmpty()
            val name = call.details?.callerDisplayName?.takeIf { it.isNotBlank() }
                ?: call.details?.contactDisplayNameCompat()
                ?: runCatching { nameLookup(number) }.getOrNull()
            CallUi(
                id = id, number = number, name = name, state = state,
                connectedAt = connectedAt[id] ?: 0L,
                canHold = call.details?.can(Call.Details.CAPABILITY_HOLD) == true,
            )
        }.filter { it.state != CallUi.State.ENDED } + hfpCalls.values.map { c -> c.copy(connectedAt = connectedAt[c.id] ?: 0L) }
    }

    private fun Call.Details.contactDisplayNameCompat(): String? =
        if (android.os.Build.VERSION.SDK_INT >= 30) contactDisplayName?.takeIf { it.isNotBlank() } else null

    private fun call(id: Int) = live[id]

    fun answer(id: Int) { if (isHfp(id)) hfp?.accept() else call(id)?.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY) }
    fun reject(id: Int) { if (isHfp(id)) hfp?.reject() else call(id)?.reject(false, null) }
    fun hangup(id: Int) {
        if (isHfp(id)) {
            val h = hfp ?: return
            val st = hfpCalls[id]?.state
            // inkomend = weigeren; anders dit gesprek beëindigen (valt terug op 'alles ophangen')
            if (st == CallUi.State.RINGING) h.reject() else if (!h.terminate(hfpNative[id])) h.terminate(null)
        } else call(id)?.disconnect()
    }
    fun hold(id: Int, on: Boolean) { if (isHfp(id)) { if (on) hfp?.hold() else hfp?.accept() } else call(id)?.let { if (on) it.hold() else it.unhold() } }
    fun dtmf(id: Int, digit: Char) { if (isHfp(id)) hfp?.dtmf(digit) else call(id)?.let { it.playDtmfTone(digit); it.stopDtmfTone() } }
    fun setMuted(on: Boolean) {
        if (hfpCalls.isNotEmpty()) { hfp?.setMuted(on); hfpMuted = on; _audio.value = _audio.value.copy(muted = on) }
        else service?.setMuted(on)
    }

    /** Audio naar de telefoon zelf (privé) of terug naar de auto. */
    fun setViaPhone(on: Boolean) {
        if (hfpCalls.isNotEmpty()) {
            if (hfp?.setAudioInCar(!on) == true) { hfpViaPhone = on; _audio.value = _audio.value.copy(viaPhone = on) }
            return
        }
        val s = service ?: return
        val mask = s.callAudioState?.supportedRouteMask ?: return
        val car = listOf(CallAudioState.ROUTE_BLUETOOTH, CallAudioState.ROUTE_SPEAKER, CallAudioState.ROUTE_WIRED_HEADSET)
            .firstOrNull { mask and it != 0 } ?: return
        s.setAudioRoute(if (on) CallAudioState.ROUTE_EARPIECE else car)
    }
}
