package nl.carroautomotive.launcher.update

import java.net.URI

/** Welke update-adressen mogen: https overal, http alleen binnen het eigen (thuis)netwerk. */
object UpdateUrls {
    fun allowed(url: String): Boolean = runCatching {
        val u = URI(url)
        when (u.scheme?.lowercase()) {
            "https" -> true
            "http" -> isPrivate(u.host.orEmpty())
            else -> false
        }
    }.getOrDefault(false)

    fun isPrivate(host: String): Boolean {
        val p = host.split('.').mapNotNull { it.toIntOrNull() }
        if (p.size != 4 || p.any { it !in 0..255 }) return false
        return p[0] == 10 || (p[0] == 192 && p[1] == 168) || (p[0] == 172 && p[1] in 16..31)
    }
}

/** De pc-server (carro server) roept elke 2 s op het netwerk: "CARRO-UPDATE 1 http://<ip>:8765/update.json". */
object LanDiscovery {
    const val PORT = 8766
    private const val PREFIX = "CARRO-UPDATE 1 "

    fun parse(msg: String): String? {
        if (!msg.startsWith(PREFIX)) return null
        val url = msg.removePrefix(PREFIX).trim()
        return url.takeIf { it.startsWith("http://") && UpdateUrls.allowed(it) }
    }
}
