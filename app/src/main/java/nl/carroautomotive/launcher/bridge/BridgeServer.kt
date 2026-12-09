package nl.carroautomotive.launcher.bridge

import android.content.Context
import android.os.Build
import android.util.Base64
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.Executors

/**
 * Kleine HTTP-server op de tablet voor het PC-dashboard (wifi). Draait met gewone app-rechten,
 * beveiligd met een pincode. Alleen bedoeld voor het eigen (thuis/werkplaats-)netwerk.
 */
class BridgeServer(private val context: Context, val pin: String, val port: Int = 8080) {

    @Volatile private var server: ServerSocket? = null
    private val pool = Executors.newFixedThreadPool(4)
    @Volatile var running = false; private set

    fun start() {
        if (running) return
        running = true
        Thread {
            runCatching {
                val s = ServerSocket(port).also { server = it }
                while (running) {
                    val client = runCatching { s.accept() }.getOrNull() ?: break
                    pool.execute { runCatching { handle(client) }.also { runCatching { client.close() } } }
                }
            }
        }.also { it.isDaemon = true }.start()
    }

    fun stop() {
        running = false
        runCatching { server?.close() }
        pool.shutdownNow()
    }

    private fun handle(client: Socket) {
        val input = BufferedReader(InputStreamReader(client.getInputStream()))
        val requestLine = input.readLine() ?: return
        val parts = requestLine.split(" ")
        if (parts.size < 2) return
        val method = parts[0]
        val rawPath = parts[1]
        var contentLength = 0
        while (true) {
            val line = input.readLine() ?: break
            if (line.isEmpty()) break
            if (line.lowercase().startsWith("content-length:")) contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
        }
        val body = if (contentLength > 0) CharArray(contentLength).also { input.read(it, 0, contentLength) }.concatToString() else ""
        val out = client.getOutputStream()
        route(method, rawPath, body, out)
        out.flush()
    }

    private fun route(method: String, rawPath: String, body: String, out: OutputStream) {
        val path = rawPath.substringBefore("?")
        val query = rawPath.substringAfter("?", "").split("&").mapNotNull {
            val k = it.substringBefore("="); val v = it.substringAfter("=", "")
            if (k.isEmpty()) null else k to URLDecoder.decode(v, "UTF-8")
        }.toMap()
        val params = if (method == "POST") parseForm(body) else query

        // Dashboard zelf is vrij; alle /api/* vereist de juiste pin
        if (path == "/" || path == "/index.html") return sendAsset(out, "bridge/dashboard.html", "text/html; charset=utf-8")
        if (path.startsWith("/api/") && params["pin"] != pin) return send(out, 403, "text/plain", "verkeerde pincode".toByteArray())

        when (path) {
            "/api/info" -> sendJson(out, info())
            "/api/props" -> sendText(out, sh("getprop"))
            "/api/packages" -> sendText(out, sh("pm list packages -f"))
            "/api/logcat" -> sendText(out, sh("logcat -d -t ${(params["n"] ?: "500")}"))
            "/api/exec" -> sendText(out, sh(params["cmd"].orEmpty()))
            "/api/ls" -> sendJson(out, listDir(params["path"] ?: "/sdcard"))
            "/api/dl" -> sendFile(out, params["path"].orEmpty())
            else -> send(out, 404, "text/plain", "niet gevonden".toByteArray())
        }
    }

    // ------------------------------------------------------------------ handlers

    private fun info(): String {
        val ip = BridgeService.wifiIp(context) ?: "?"
        fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")
        return """{"model":"${esc(Build.MODEL)}","device":"${esc(Build.DEVICE)}","board":"${esc(Build.BOARD)}",""" +
            """"fingerprint":"${esc(Build.FINGERPRINT)}","android":"${Build.VERSION.RELEASE}","sdk":${Build.VERSION.SDK_INT},""" +
            """"ip":"$ip","carro":"${nl.carroautomotive.launcher.BuildConfig.VERSION_NAME}"}"""
    }

    private fun listDir(path: String): String {
        val dir = File(path)
        val items = runCatching {
            dir.listFiles()?.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })?.joinToString(",") { f ->
                """{"name":"${f.name.replace("\"","\\\"")}","dir":${f.isDirectory},"size":${f.length()}}"""
            }.orEmpty()
        }.getOrDefault("")
        return """{"path":"${path.replace("\"","\\\"")}","parent":"${(dir.parent ?: "/").replace("\"","\\\"")}","items":[$items]}"""
    }

    private fun sh(cmd: String): String = if (cmd.isBlank()) "" else runCatching {
        val p = ProcessBuilder("sh", "-c", cmd).redirectErrorStream(true).start()
        val o = p.inputStream.bufferedReader().readText(); p.waitFor(); o
    }.getOrElse { "(fout: ${it.message})" }

    private fun parseForm(body: String): Map<String, String> = body.split("&").mapNotNull {
        val k = it.substringBefore("="); val v = it.substringAfter("=", "")
        if (k.isEmpty()) null else k to URLDecoder.decode(v.replace("+", " "), "UTF-8")
    }.toMap()

    // ------------------------------------------------------------------ http helpers

    private fun send(out: OutputStream, code: Int, type: String, bytes: ByteArray) {
        val reason = mapOf(200 to "OK", 403 to "Forbidden", 404 to "Not Found").getOrDefault(code, "OK")
        out.write(("HTTP/1.1 $code $reason\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\nAccess-Control-Allow-Origin: *\r\nConnection: close\r\n\r\n").toByteArray())
        out.write(bytes)
    }

    private fun sendText(out: OutputStream, s: String) = send(out, 200, "text/plain; charset=utf-8", s.toByteArray())
    private fun sendJson(out: OutputStream, s: String) = send(out, 200, "application/json; charset=utf-8", s.toByteArray())

    private fun sendAsset(out: OutputStream, name: String, type: String) = runCatching {
        send(out, 200, type, context.assets.open(name).readBytes())
    }.getOrElse { send(out, 404, "text/plain", "asset?".toByteArray()) }

    private fun sendFile(out: OutputStream, path: String) {
        val f = File(path)
        if (!f.isFile || !f.canRead()) return send(out, 404, "text/plain", "geen bestand".toByteArray())
        out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\nContent-Length: ${f.length()}\r\nContent-Disposition: attachment; filename=\"${f.name}\"\r\nConnection: close\r\n\r\n").toByteArray())
        f.inputStream().use { it.copyTo(out) }
    }
}
