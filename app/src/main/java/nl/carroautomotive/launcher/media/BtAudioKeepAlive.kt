package nl.carroautomotive.launcher.media

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log

/**
 * Junsun/MT8163: de headunit zet de audio-uitgang alleen open zolang een app op de unit zelf geluid
 * afspeelt. Bluetooth-muziek van de telefoon telt daar niet voor mee, waardoor je die alleen een paar
 * seconden hoort nadat je ergens op tikt (het tikgeluid opent de uitgang even).
 *
 * Oplossing: zolang er Bluetooth-muziek speelt, speelt Carro een stille geluidsstroom (allemaal nullen,
 * in een lus zonder CPU-gebruik). De uitgang blijft open; zodra de muziek stopt, sluiten we hem weer.
 */
class BtAudioKeepAlive {

    private var track: AudioTrack? = null

    fun set(on: Boolean) {
        if (on == (track != null)) return
        if (on) start() else stop()
    }

    private fun start() {
        runCatching {
            val rate = 44_100
            val frames = rate / 2 // 0,5 s stilte, eindeloos herhaald
            val t = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(frames * 4)
                .build()
            t.write(ShortArray(frames * 2), 0, frames * 2)
            t.setLoopPoints(0, frames, -1)
            t.play()
            track = t
            Log.i(TAG, "stil audiokanaal open (Bluetooth-muziek speelt)")
        }.onFailure { Log.w(TAG, "stil audiokanaal openen mislukt", it) }
    }

    private fun stop() {
        track?.let { t -> runCatching { t.stop() }; t.release() }
        track = null
        Log.i(TAG, "stil audiokanaal dicht")
    }

    companion object {
        private const val TAG = "CarroBtAudio"
        const val ACTION_A2DP_SINK_PLAYING = "android.bluetooth.a2dp-sink.profile.action.PLAYING_STATE_CHANGED"
        const val ACTION_A2DP_SINK_CONNECTION = "android.bluetooth.a2dp-sink.profile.action.CONNECTION_STATE_CHANGED"
        const val EXTRA_STATE = "android.bluetooth.profile.extra.STATE"
        const val STATE_PLAYING = 10

        fun wanted(enabled: Boolean, a2dpPlaying: Boolean, btSessionPlaying: Boolean) =
            enabled && (a2dpPlaying || btSessionPlaying)
    }
}
