package nl.carroautomotive.launcher.system

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/** Voert shell-commando's uit als root (via `su`), met time-out zodat de UI nooit blijft hangen. */
object RootShell {

    data class Result(val exitCode: Int, val output: String) {
        val ok: Boolean get() = exitCode == 0
    }

    private val suLocations = listOf(
        "/system/xbin/su", "/system/bin/su", "/sbin/su", "/su/bin/su",
        "/system/sbin/su", "/vendor/bin/su", "/debug_ramdisk/su", "/data/adb/magisk",
    )

    /** Goedkope check zonder su-prompt te triggeren. */
    fun suBinaryPresent(): Boolean = suLocations.any { File(it).exists() } ||
        System.getenv("PATH").orEmpty().split(':').any { File(it, "su").exists() }

    @Volatile private var cachedRoot: Boolean? = null

    /** Vraagt echt root aan (kan een Magisk/SuperSU-prompt tonen). */
    suspend fun isRootAvailable(refresh: Boolean = false): Boolean {
        if (!refresh) cachedRoot?.let { return it }
        val ok = suBinaryPresent() && run(listOf("id"), timeoutMs = 15_000).let { it.ok && "uid=0" in it.output }
        cachedRoot = ok
        return ok
    }

    /** Voert een commando uit met gewone app-rechten (geen su). */
    suspend fun runShell(command: String, timeoutMs: Long = 20_000): Result = withContext(Dispatchers.IO) {
        val process = try {
            ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start()
        } catch (e: Exception) {
            return@withContext Result(-1, e.message.orEmpty())
        }
        val reader = kotlinx.coroutines.CoroutineScope(Dispatchers.IO).async { process.inputStream.bufferedReader().readText() }
        val code = withTimeoutOrNull(timeoutMs) { runInterruptible { process.waitFor() } }
        if (code == null) { process.destroy(); reader.cancel(); Result(-2, "time-out na ${timeoutMs / 1000}s") }
        else Result(code, reader.await().trim())
    }

    /** Zoekt su-bestanden en of ze uitvoerbaar zijn (diagnose). */
    fun suReport(): String = suLocations.joinToString("\n") { path ->
        val f = File(path)
        "$path: " + when {
            !f.exists() -> "niet aanwezig"
            f.canExecute() -> "aanwezig, uitvoerbaar"
            else -> "aanwezig, NIET uitvoerbaar"
        }
    }

    suspend fun run(commands: List<String>, timeoutMs: Long = 30_000): Result = withContext(Dispatchers.IO) {
        val process = try {
            ProcessBuilder("su").redirectErrorStream(true).start()
        } catch (e: Exception) {
            return@withContext Result(-1, e.message.orEmpty())
        }
        coroutineScope {
            val reader = async(Dispatchers.IO) { process.inputStream.bufferedReader().readText() }
            try {
                process.outputStream.bufferedWriter().use { w ->
                    commands.forEach { w.write(it); w.write("\n") }
                    w.write("exit\n")
                }
            } catch (_: Exception) { /* proces al beëindigd; exitcode vertelt de rest */ }
            val code = withTimeoutOrNull(timeoutMs) { runInterruptible { process.waitFor() } }
            if (code == null) {
                process.destroy()
                reader.cancel()
                Result(-2, "time-out na ${timeoutMs / 1000}s")
            } else {
                Result(code, reader.await().trim())
            }
        }
    }

    /** Voert commando's één voor één uit en stopt bij de eerste fout (met duidelijke melding). */
    suspend fun runStrict(commands: List<String>): Result {
        val script = buildString {
            commands.forEachIndexed { i, c ->
                append(c).append(" || { echo \"CARRO_FAIL ${i + 1}: \"; exit 1; }\n")
            }
        }
        return run(listOf(script.trimEnd()))
    }
}
