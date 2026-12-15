package nl.carroautomotive.launcher.phone

/**
 * Korte belgeluiden: 'verbonden' zodra een gesprek wordt opgenomen (inkomend of uitgaand) en
 * 'opgehangen' als het laatste gesprek eindigt. Een gemist of geweigerd gesprek blijft stil.
 */
object CallTones {
    enum class Tone { CONNECTED, ENDED }

    fun next(before: Map<Int, CallUi.State>, after: Map<Int, CallUi.State>): Tone? {
        val live = after.filterValues { it != CallUi.State.ENDED }
        val connected = live.any { (id, s) -> s == CallUi.State.ACTIVE && before[id].let { it == CallUi.State.RINGING || it == CallUi.State.DIALING } }
        if (connected) return Tone.CONNECTED
        // Alleen geluid als er daarna geen gesprek meer loopt, en er echt gebeld werd (niet alleen overgegaan)
        val endedReal = before.any { (id, s) -> s != CallUi.State.RINGING && s != CallUi.State.ENDED && id !in live }
        return if (endedReal && live.isEmpty()) Tone.ENDED else null
    }
}
