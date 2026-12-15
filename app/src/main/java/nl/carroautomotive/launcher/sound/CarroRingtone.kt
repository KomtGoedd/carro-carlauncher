package nl.carroautomotive.launcher.sound

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Log
import nl.carroautomotive.launcher.R
import nl.carroautomotive.launcher.core.Prefs

/**
 * Biedt de Carro-beltoon aan als content://…ringtone/carro_ring, zodat ook de Bluetooth-stack
 * (een ander proces) hem kan afspelen. Alleen lezen; er staat niets geheims in.
 */
class RingtoneProvider : ContentProvider() {
    override fun onCreate() = true

    override fun getType(uri: Uri) = MIME

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? =
        if (mode != "r") null else context?.resources?.openRawResourceFd(R.raw.carro_ring)

    /**
     * Ook de gewone bestandsroute (o.a. `content read` en sommige spelers vragen een heel bestand,
     * geen stuk uit de APK): een kopie in de app-opslag, ververst als de beltoon verandert.
     */
    override fun openFile(uri: Uri, mode: String): android.os.ParcelFileDescriptor? {
        if (mode != "r") return null
        val ctx = context ?: return null
        val file = java.io.File(ctx.noBackupFilesDir, "carro_ring.wav")
        ctx.resources.openRawResourceFd(R.raw.carro_ring).use { fd ->
            if (!file.exists() || file.length() != fd.length) {
                val tmp = java.io.File(file.path + ".tmp")
                fd.createInputStream().use { input -> tmp.outputStream().use { input.copyTo(it) } }
                tmp.renameTo(file)
            }
        }
        return android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor {
        val size = runCatching { context?.resources?.openRawResourceFd(R.raw.carro_ring)?.use { it.length } }.getOrNull() ?: 0L
        val all = mapOf<String, Any>(
            OpenableColumns.DISPLAY_NAME to "Carro", "title" to "Carro", OpenableColumns.SIZE to size, "mime_type" to MIME,
        )
        val cols = projection?.filter { it in all }?.toTypedArray() ?: all.keys.toTypedArray()
        return MatrixCursor(cols).apply { addRow(cols.map { all[it] }) }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0

    companion object { const val MIME = "audio/x-wav" }
}

/** Zet de Carro-beltoon als systeembeltoon, of de vorige weer terug (zie [RingtonePlan]). */
class CarroRingtone(private val context: Context, private val prefs: Prefs) {
    private val authority = context.packageName + ".ringtone"
    val uri: Uri = Uri.parse("content://$authority/carro_ring")

    private fun canWrite() = Settings.System.canWrite(context) ||
        context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun apply(enabled: Boolean) {
        if (!canWrite()) return
        runCatching {
            val current = Settings.System.getString(context.contentResolver, Settings.System.RINGTONE)
            when (val a = RingtonePlan.decide(enabled, current, authority, prefs.savedRingtone)) {
                RingtonePlan.Action.None -> Unit
                is RingtonePlan.Action.Set -> {
                    prefs.savedRingtone = a.save.orEmpty()
                    RingtoneManager.setActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE, uri)
                    Log.i(TAG, "Carro-beltoon ingesteld (vorige: ${a.save})")
                }
                is RingtonePlan.Action.Restore -> {
                    RingtoneManager.setActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE, a.value?.takeIf { it.isNotBlank() }?.let(Uri::parse))
                    prefs.savedRingtone = null
                    Log.i(TAG, "vorige beltoon teruggezet: ${a.value}")
                }
            }
        }.onFailure { Log.w(TAG, "beltoon instellen mislukt", it) }
    }

    private companion object { const val TAG = "CarroRingtone" }
}
