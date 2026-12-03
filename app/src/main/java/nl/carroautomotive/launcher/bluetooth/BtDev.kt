package nl.carroautomotive.launcher.bluetooth

import androidx.compose.runtime.Immutable

@Immutable
data class BtDev(
    val address: String,
    val name: String?,
    val kind: Kind,
    val bonded: Boolean,
    /** Verbonden voor bellen (HFP). */
    val calls: Boolean,
    /** Verbonden voor muziek (A2DP). */
    val audio: Boolean,
    val bonding: Boolean = false,
) {
    enum class Kind { PHONE, AUDIO, COMPUTER, OTHER }

    val connected get() = calls || audio
    val displayName get() = name?.takeIf { it.isNotBlank() } ?: "Onbekend apparaat"
    val statusText get() = status(calls, audio, bonding)

    companion object {
        fun status(calls: Boolean, audio: Boolean, bonding: Boolean) = when {
            bonding -> "Koppelen…"
            calls && audio -> "Verbonden · bellen en muziek"
            calls -> "Verbonden · alleen bellen"
            audio -> "Verbonden · alleen muziek"
            else -> "Niet verbonden"
        }

        fun sorted(list: List<BtDev>) = list.sortedWith(compareByDescending<BtDev> { it.connected }.thenBy { it.displayName.lowercase() })
    }
}
