package nl.carroautomotive.launcher.carplay

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Wat een melding van ZLink/CPLink zegt over de verbinding. */
data class LinkHint(val connected: Boolean, val phone: PhoneProjection.Phone?)

object LinkText {
    private val negative = listOf("disconnect", "not connected", "niet verbonden", "waiting", "wachten", "未连接", "断开", "等待", "searching", "zoeken")
    private val positive = listOf("connected", "verbonden", "已连接", "carplay", "android auto", "projecting", "running carplay")

    /** null = de melding zegt niets over de verbinding. */
    fun parse(title: String?, text: String?): LinkHint? {
        val t = listOfNotNull(title, text).joinToString(" ").lowercase()
        if (negative.any { it in t }) return LinkHint(false, null)
        val connectedWord = listOf("connected", "verbonden", "已连接", "projecting").any { it in t }
        val phone = when {
            "android auto" in t -> PhoneProjection.Phone.ANDROID
            "carplay" in t -> PhoneProjection.Phone.IPHONE
            else -> null
        }
        if (!connectedWord && phone == null) return null
        return LinkHint(true, phone).takeIf { positive.any { p -> p in t } }
    }
}

/**
 * Draadloze CarPlay/Android Auto via ZLink geeft geen USB-signaal. Deze staat combineert wat we wél zien:
 * meldingen en mediasessies van de Phone Link-app.
 */
object ProjectionState {
    private val _hint = MutableStateFlow<LinkHint?>(null)
    val hint: StateFlow<LinkHint?> = _hint.asStateFlow()

    /** Laatste meldingen van Phone Link-apps, voor de diagnose. */
    val recent = ArrayDeque<String>()

    /** Pakket van de Phone Link-app die zich het laatst meldde. */
    @Volatile var pkg: String? = null

    fun notification(pkg: String, title: String?, text: String?, template: String?, ongoing: Boolean) {
        this.pkg = pkg
        synchronized(recent) {
            recent.addLast("$pkg · '${title.orEmpty()}' · '${text.orEmpty()}' · ${template.orEmpty().substringAfterLast('$')} · ongoing=$ongoing")
            while (recent.size > 8) recent.removeFirst()
        }
        LinkText.parse(title, text)?.let { _hint.value = it }
    }

    fun removed() { _hint.value = null }

    /** Er is een mediasessie van de Phone Link-app actief: dan is er een telefoon verbonden. */
    fun sessionSeen(active: Boolean) {
        if (active && _hint.value?.connected != true) _hint.value = LinkHint(true, _hint.value?.phone)
    }
}
