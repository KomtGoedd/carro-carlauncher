package nl.carroautomotive.launcher.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import nl.carroautomotive.launcher.R

/**
 * Eigen, rustige touch-geluiden (gegenereerd in tools/generate_assets.py) in plaats van
 * de schelle standaard-klik. SoundPool houdt ze in het geheugen: latentie < 10 ms.
 */
class SoundFx(context: Context) {

    enum class Kind { TAP, OPEN, BACK, TOGGLE, CALL_CONNECTED, CALL_ENDED }

    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                // Als media afspelen: Junsun zet bij systeemgeluiden de muziek even zachter (ducking)
                // en het systeemvolume staat los van de volumeregelaar. Als media mengen de tikjes gewoon mee.
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val ids = mapOf(
        Kind.TAP to pool.load(context, R.raw.fx_tap, 1),
        Kind.OPEN to pool.load(context, R.raw.fx_open, 1),
        Kind.BACK to pool.load(context, R.raw.fx_back, 1),
        Kind.TOGGLE to pool.load(context, R.raw.fx_toggle, 1),
        Kind.CALL_CONNECTED to pool.load(context, R.raw.fx_call_connect, 1),
        Kind.CALL_ENDED to pool.load(context, R.raw.fx_call_end, 1),
    )

    @Volatile var enabled: Boolean = true
    @Volatile var volume: Float = 0.7f

    fun play(kind: Kind) {
        if (!enabled || volume <= 0f) return
        val id = ids[kind] ?: return
        // kwadratisch: de regelaar voelt dan gelijkmatig aan (het oor hoort logaritmisch)
        val v = (volume * volume).coerceIn(0f, 1f)
        pool.play(id, v, v, 1, 0, 1f)
    }

    @Volatile var callSounds: Boolean = true

    /** Belgeluid ('verbonden'/'opgehangen'): los van de tikgeluiden, altijd goed hoorbaar. */
    fun playCall(kind: Kind) {
        if (!callSounds) return
        val id = ids[kind] ?: return
        pool.play(id, 0.9f, 0.9f, 2, 0, 1f)
    }
}
