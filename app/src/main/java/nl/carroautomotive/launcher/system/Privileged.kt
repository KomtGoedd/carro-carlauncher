package nl.carroautomotive.launcher.system

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Systeeminstellingen wijzigen zonder root waar dat kan. De PC-installer geeft Carro
 * `WRITE_SECURE_SETTINGS` (via adb); valt dat weg, dan proberen we root.
 */
class Privileged(private val context: Context) {

    enum class Table { GLOBAL, SECURE, SYSTEM }

    private val cr = context.contentResolver
    private val keyRe = Regex("^[a-z_][a-z0-9_.]*$")
    private val valueRe = Regex("^-?[A-Za-z0-9_.:/-]*$")

    val hasSecureSettings: Boolean
        get() = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    val hasReadLogs: Boolean
        get() = context.checkSelfPermission(Manifest.permission.READ_LOGS) == PackageManager.PERMISSION_GRANTED

    fun get(table: Table, key: String): String? = runCatching {
        when (table) {
            Table.GLOBAL -> Settings.Global.getString(cr, key)
            Table.SECURE -> Settings.Secure.getString(cr, key)
            Table.SYSTEM -> Settings.System.getString(cr, key)
        }
    }.getOrNull()

    suspend fun put(table: Table, key: String, value: String): Boolean {
        require(keyRe.matches(key) && valueRe.matches(value)) { "ongeldige instelling" }
        if (hasSecureSettings) {
            val ok = runCatching {
                when (table) {
                    Table.GLOBAL -> Settings.Global.putString(cr, key, value)
                    Table.SECURE -> Settings.Secure.putString(cr, key, value)
                    Table.SYSTEM -> Settings.System.putString(cr, key, value)
                }
            }.getOrDefault(false)
            if (ok) return true
        }
        return root("settings put ${table.name.lowercase()} $key $value")
    }

    /** Eén of meer shell-commando's als root; false als er geen root is of het mislukt. */
    suspend fun root(vararg commands: String): Boolean =
        RootShell.isRootAvailable() && RootShell.runStrict(commands.toList()).ok

    suspend fun rootOutput(command: String): String? =
        if (RootShell.isRootAvailable()) RootShell.run(listOf(command)).takeIf { it.ok }?.output else null

    companion object {
        /** Schrijft een bestand naar Download/Carro (werkt zonder root op elke Android-versie). */
        suspend fun saveToDownloads(context: Context, name: String, mime: String, bytes: ByteArray): String = withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Carro")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("kan $name niet aanmaken")
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Carro").apply { mkdirs() }
                File(dir, name).writeBytes(bytes)
            }
            "Download/Carro/$name"
        }
    }
}
