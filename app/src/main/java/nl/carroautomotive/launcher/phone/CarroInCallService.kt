package nl.carroautomotive.launcher.phone

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService

/**
 * Android geeft (Bluetooth-)gesprekken aan de standaard telefoon-app. Is Carro dat, dan komt
 * elk gesprek hier binnen en tonen we het Carro-belscherm in plaats van het fabrieksscherm.
 */
class CarroInCallService : InCallService() {

    override fun onCreate() {
        super.onCreate()
        CallManager.attach(this)
    }

    override fun onCallAdded(call: Call) {
        CallManager.added(call)
        startActivity(
            Intent(this, PhoneActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                .putExtra(PhoneActivity.EXTRA_IN_CALL, true),
        )
    }

    override fun onCallRemoved(call: Call) = CallManager.removed(call)

    @Deprecated("Vervangen door onCallEndpointChanged op API 34, maar nodig voor Android 7–13")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) = CallManager.audioChanged(audioState)

    override fun onDestroy() {
        CallManager.detach()
        super.onDestroy()
    }
}
