package nl.carroautomotive.launcher.system

import android.content.ContentValues
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Exporteert alles wat een gewone app (zonder root) kan verzamelen over het toestel, als één zip:
 * systeem-eigenschappen, pakketlijst, instellingen, partitie-indeling, logs én de APK's van de
 * fabriekslauncher en vendor-apps (radio/CAN/Bluetooth/factory). Bedoeld om te delen voor analyse.
 * Bevat GEEN contacten, media of persoonlijke bestanden.
 */
object SystemExport {

    private val vendorHints = listOf(
        "launcher", "home", "desktop", "allwinner", "softwinner", "sw.", "swlauncher",
        "radio", "fm", "dvd", "canbus", "can.", "mcu", "factory", "einksetting", "carsetting",
        "car.", "dvr", "avm", "camera", "bt", "bluetooth", "ts.", "syu", "hcn", "autochips",
        "zlink", "cplink", "autokit", "einfochips", "settings", "navi", "eng", "diag", "aux",
    )

    data class Result(val path: String, val summary: String)

    fun export(context: Context, withApks: Boolean = true): Result {
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date())
        val name = (if (withApks) "carro-export-" else "carro-info-") + stamp + ".zip"
        var included = 0
        var skipped = 0
        val stream = openDownloads(context, name)
        ZipOutputStream(stream).use { zip ->
            // --- tekstuele diagnose ---
            zip.text("info.txt", buildString {
                appendLine("CARRO SYSTEEM-EXPORT $stamp  (Carro ${nl.carroautomotive.launcher.BuildConfig.VERSION_NAME})")
                appendLine("Build: ${Build.MANUFACTURER} ${Build.MODEL} / ${Build.DEVICE} / ${Build.BOARD}")
                appendLine("Fingerprint: ${Build.FINGERPRINT}")
                appendLine()
                sh("getprop").let { appendLine("== GETPROP =="); appendLine(it) }
            })
            zip.text("packages.txt", sh("pm list packages -f"))
            zip.text("partitions.txt", "== /proc/partitions ==\n" + sh("cat /proc/partitions") +
                "\n\n== /dev/block/by-name ==\n" + sh("ls -l /dev/block/by-name") +
                "\n\n== bootdevice ==\n" + sh("ls -l /dev/block/platform/*/by-name 2>/dev/null") +
                "\n\n== mounts ==\n" + sh("cat /proc/mounts"))
            zip.text("hardware.txt", "== cpuinfo ==\n" + sh("cat /proc/cpuinfo") +
                "\n\n== meminfo ==\n" + sh("cat /proc/meminfo") + "\n\n== df ==\n" + sh("df"))
            zip.text("settings.txt", listOf("system", "secure", "global").joinToString("\n\n") {
                "== $it ==\n" + sh("settings list $it")
            })
            runCatching { zip.file("build.prop.system", File("/system/build.prop")) }
            runCatching { zip.file("build.prop.vendor", File("/vendor/build.prop")) }
            zip.text("home.txt", sh("cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.HOME") +
                "\n\n== default home ==\n" + sh("cmd shortcut get-default-launcher 2>/dev/null; dumpsys package preferred-activities 2>/dev/null | grep -i home"))
            zip.text("logcat.txt", sh("logcat -d -t 2000"))
            zip.text("su.txt", RootShell.suReport())

            // --- APK's van launcher + vendor-apps (optioneel; weglaten = kleine, uploadbare zip) ---
            val pm = context.packageManager
            if (withApks) {
            val self = context.packageName
            @Suppress("DEPRECATION")
            val packages = pm.getInstalledApplications(0)
            for (ai in packages) {
                if (ai.packageName == self) continue
                val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val name2 = ai.packageName.lowercase()
                val interesting = vendorHints.any { name2.contains(it) }
                if (!interesting && ai.packageName.startsWith("com.android.") && !name2.contains("launcher")) continue
                if (!interesting && !isSystem) continue
                val src = ai.sourceDir?.let { File(it) } ?: continue
                if (!src.exists() || src.length() > 80L * 1024 * 1024) { skipped++; continue }
                runCatching { zip.file("apks/${ai.packageName}.apk", src); included++ }.onFailure { skipped++ }
            }
            }
            zip.text("README.txt", "Open eerst info.txt, packages.txt en partitions.txt.\n" +
                "apks/ bevat de fabriekslauncher en vendor-apps ($included APK's; $skipped overgeslagen).\n" +
                "Geen contacten, media of persoonlijke bestanden.\n")
        }
        return Result("Download/Carro/$name", "$included vendor-/launcher-APK's + systeeminfo")
    }

    private fun ZipOutputStream.text(entry: String, content: String) {
        putNextEntry(ZipEntry(entry)); write(content.toByteArray()); closeEntry()
    }

    private fun ZipOutputStream.file(entry: String, f: File) {
        putNextEntry(ZipEntry(entry)); f.inputStream().use { it.copyTo(this) }; closeEntry()
    }

    private fun sh(cmd: String): String = runCatching {
        val p = ProcessBuilder("sh", "-c", cmd).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        p.waitFor()
        out.ifBlank { "(geen uitvoer)" }
    }.getOrElse { "(fout: ${it.message})" }

    private fun openDownloads(context: Context, name: String): OutputStream {
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "application/zip")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Carro")
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("kan bestand niet aanmaken")
            return context.contentResolver.openOutputStream(uri) ?: error("kan niet schrijven")
        }
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Carro").apply { mkdirs() }
        return File(dir, name).outputStream()
    }
}
