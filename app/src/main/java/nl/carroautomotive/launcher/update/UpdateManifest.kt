package nl.carroautomotive.launcher.update

import java.net.URI

/**
 * Het update-bestand op de server (update.json), bijv.
 * `{"versionCode":5,"versionName":"1.3.0","apk":"CarroLauncher.apk","sha256":"…","notes":"…"}`.
 * Een relatieve apk-link wordt naast het manifest gezocht. Alleen https, en de APK moet exact
 * de sha256 hebben, anders installeren we niets.
 */
data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val notes: String,
) {
    fun isNewerThan(currentVersionCode: Int) = versionCode > currentVersionCode

    companion object {
        private val hex64 = Regex("^[0-9a-fA-F]{64}$")

        fun parse(json: String, manifestUrl: String): UpdateManifest? = runCatching {
            val o = FlatJson.parse(json) ?: return null
            val code = (o["versionCode"] as? Number)?.toInt() ?: return null
            val name = o["versionName"] as? String ?: return null
            val apk = o["apk"] as? String ?: return null
            val sha = (o["sha256"] as? String)?.takeIf { hex64.matches(it) }?.lowercase() ?: return null
            val url = URI(manifestUrl).resolve(apk).toString()
            // https, of http binnen het thuisnetwerk (de pc-server); nooit http van internet
            if (!UpdateUrls.allowed(url)) return null
            if (url.startsWith("http://") && !manifestUrl.startsWith("http://")) return null
            UpdateManifest(code, name, url, sha, o["notes"] as? String ?: "")
        }.getOrNull()
    }
}

/** Minimale JSON-lezer voor één plat object (strings, getallen, booleans). Geen extra library nodig. */
internal object FlatJson {
    fun parse(s: String): Map<String, Any?>? {
        var i = 0
        fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun str(): String {
            if (s[i] != '"') error("string verwacht")
            i++
            val b = StringBuilder()
            while (s[i] != '"') {
                val c = s[i++]
                if (c != '\\') { b.append(c); continue }
                when (val e = s[i++]) {
                    'n' -> b.append('\n'); 't' -> b.append('\t'); 'r' -> b.append('\r')
                    'b' -> b.append('\b'); 'f' -> b.append('\u000C')
                    'u' -> { b.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                    else -> b.append(e)
                }
            }
            i++
            return b.toString()
        }
        fun value(): Any? {
            ws()
            return when {
                s[i] == '"' -> str()
                s.startsWith("true", i) -> { i += 4; true }
                s.startsWith("false", i) -> { i += 5; false }
                s.startsWith("null", i) -> { i += 4; null }
                else -> {
                    val start = i
                    while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
                    val n = s.substring(start, i)
                    n.toLongOrNull() ?: n.toDoubleOrNull() ?: error("waarde verwacht")
                }
            }
        }
        return runCatching {
            val out = LinkedHashMap<String, Any?>()
            ws(); if (s[i] != '{') return null; i++
            ws()
            if (s[i] == '}') return out
            while (true) {
                ws(); val k = str(); ws()
                if (s[i] != ':') return null; i++
                out[k] = value(); ws()
                when (s[i]) { ',' -> i++; '}' -> return out; else -> return null }
            }
            @Suppress("UNREACHABLE_CODE") out
        }.getOrNull()
    }
}
