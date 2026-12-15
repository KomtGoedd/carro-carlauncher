package nl.carroautomotive.launcher.media

/**
 * Meldingstoegang zonder root: met WRITE_SECURE_SETTINGS (via adb gegeven) mag Carro zijn eigen
 * luisteraar toevoegen aan 'enabled_notification_listeners'. Android bindt hem daarna vanzelf.
 */
object ListenerSetting {
    const val KEY = "enabled_notification_listeners"

    /** De ':'-gescheiden lijst met [component] erbij; bestaande luisteraars blijven, geen dubbelen. */
    fun withComponent(current: String?, component: String): String =
        (current.orEmpty().split(':').map { it.trim() }.filter { it.isNotEmpty() && it != component } + component)
            .joinToString(":")
}

/**
 * Bluetooth-muziek die de telefoon zélf start (bijv. bij het instappen) krijgt op Android 9 géén
 * audiofocus: de A2DP-sink zet het geluid dan op stil (in de log: 'set_focus_state_event: state=0').
 * Een AVRCP-'play' vanaf de headunit laat de sink wél focus vragen. Daarom sturen we één 'play' zodra
 * de sink begint te spelen; de telefoon speelt al, dus dat verandert verder niets.
 */
object BtFocusKick {
    /** Minimale tijd tussen twee kicks (voorkomt een lus als de telefoon even hapert). */
    const val COOLDOWN_MS = 8_000L

    fun shouldKick(wasPlaying: Boolean, nowPlaying: Boolean, lastKickAt: Long, now: Long): Boolean =
        nowPlaying && !wasPlaying && (lastKickAt <= 0L || now - lastKickAt >= COOLDOWN_MS)
}
