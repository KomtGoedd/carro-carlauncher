package nl.carroautomotive.launcher.system

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.carroautomotive.launcher.core.Prefs
import java.io.File

/**
 * De 'installer'-acties: Carro de launcher maken, oude launcher uitschakelen/herstellen,
 * bootanimatie installeren en opstartlogo exporteren. Root-paden gebruiken [RootShell];
 * zonder root valt alles terug op stappen die Android wél toestaat (of het PC-script).
 */
class SystemActions(
    private val context: Context,
    private val prefs: Prefs,
    val home: HomeLaunchers = HomeLaunchers(context),
) {

    sealed interface Outcome {
        data class Done(val message: String) : Outcome
        data class Partial(val message: String) : Outcome
        data class Failed(val message: String) : Outcome
    }

    fun previewTakeover(force: Boolean = false): TakeoverPlan =
        TakeoverPlanner.plan(home.selfPackage, home.candidates(), Build.VERSION.SDK_INT, force)

    suspend fun takeOver(force: Boolean = false): Outcome {
        if (!RootShell.isRootAvailable()) {
            return Outcome.Failed("Geen root. Kies Carro als standaard-startscherm, of gebruik het installer-script op de PC om de oude launcher uit te schakelen.")
        }
        val plan = previewTakeover(force)
        val result = RootShell.runStrict(plan.commands(home.selfComponent))
        if (!result.ok) return Outcome.Failed("Uitschakelen mislukt: ${result.output.take(200)}")
        prefs.setDisabledLaunchers(prefs.state.value.disabledLaunchers + plan.toDisable)
        val names = plan.toDisable.joinToString { home.label(it) }
        return if (plan.kept.isEmpty()) {
            Outcome.Done(if (names.isEmpty()) "Carro is nu het startscherm." else "Carro is nu het startscherm. Uitgeschakeld: $names.")
        } else {
            Outcome.Partial(
                "Carro is nu het startscherm. Bewust niet uitgeschakeld: " +
                    plan.kept.joinToString { "${home.label(it.packageName)} (${it.reason})" } + ".",
            )
        }
    }

    suspend fun restoreOldLaunchers(): Outcome {
        val disabled = prefs.state.value.disabledLaunchers
        if (disabled.isEmpty()) return Outcome.Done("Er zijn geen launchers door Carro uitgeschakeld.")
        if (!RootShell.isRootAvailable()) return Outcome.Failed("Root nodig. Gebruik anders: installer/restore-launcher op de PC.")
        val r = RootShell.run(TakeoverPlanner.restoreCommands(disabled))
        if (!r.ok) return Outcome.Failed("Herstellen mislukt: ${r.output.take(200)}")
        prefs.setDisabledLaunchers(emptyList())
        return Outcome.Done("Oude launcher(s) weer ingeschakeld. Druk op Home om te kiezen.")
    }

    suspend fun installBootAnimation(): Outcome = withContext(Dispatchers.IO) {
        if (!RootShell.isRootAvailable()) {
            return@withContext Outcome.Failed("De bootanimatie vervangen vereist root. Gebruik zonder root het opstartlogo via het fabrieksmenu (zie 'Exporteer opstartlogo').")
        }
        val staged = File(context.cacheDir, "carro_bootanimation.zip")
        context.assets.open("bootanimation.zip").use { input -> staged.outputStream().use { input.copyTo(it) } }
        val tmp = "/data/local/tmp/carro_bootanimation.zip"
        val probe = RootShell.run(
            listOf(
                "cp -f ${staged.absolutePath} $tmp && chmod 644 $tmp",
                "for f in ${BootAnimationPlanner.searchOrder.joinToString(" ")}; do [ -f \$f ] && echo FOUND:\$f; done",
                "{ [ -d /data/adb/magisk ] || command -v magisk >/dev/null 2>&1; } && echo MAGISK:yes",
            ),
        )
        if (!probe.ok && "FOUND" !in probe.output) return@withContext Outcome.Failed("Voorbereiden mislukt: ${probe.output.take(200)}")
        val existing = probe.output.lines().filter { it.startsWith("FOUND:") }.map { it.removePrefix("FOUND:").trim() }.toSet()
        val magisk = probe.output.contains("MAGISK:yes")
        val plan = BootAnimationPlanner.plan(tmp, magisk, existing)
        val r = RootShell.runStrict(plan.commands + "rm -f $tmp")
        if (!r.ok) {
            RootShell.run(listOf("rm -f $tmp"))
            return@withContext Outcome.Failed("Installeren mislukt (systeempartitie niet schrijfbaar?): ${r.output.take(200)}")
        }
        prefs.setBootAnim(plan.method.name, plan.target)
        val how = if (plan.method == BootAnimationPlanner.Method.MAGISK_MODULE) "als Magisk-module" else "in ${plan.target} (origineel bewaard in ${BootAnimationPlanner.BACKUP_DIR})"
        Outcome.Done("Carro-bootanimatie geïnstalleerd $how. Zichtbaar bij de volgende volledige herstart.")
    }

    suspend fun restoreBootAnimation(): Outcome {
        val s = prefs.state.value
        val method = s.bootAnimMethod?.let { runCatching { BootAnimationPlanner.Method.valueOf(it) }.getOrNull() }
            ?: return Outcome.Done("Er is geen Carro-bootanimatie geïnstalleerd.")
        if (!RootShell.isRootAvailable()) return Outcome.Failed("Root nodig om terug te zetten.")
        val plan = BootAnimationPlanner.Plan(method, s.bootAnimTarget.orEmpty(), emptyList())
        val r = RootShell.runStrict(BootAnimationPlanner.restoreCommands(plan))
        if (!r.ok) return Outcome.Failed("Terugzetten mislukt: ${r.output.take(200)}")
        prefs.setBootAnim(null, null)
        return Outcome.Done("Originele bootanimatie teruggezet.")
    }

    /**
     * Zet het opstartlogo (1280x720 en 1024x600) in Downloads/Carro, zodat je het in het
     * fabrieksmenu van de headunit ('Opstartlogo' / 'Boot logo') kunt kiezen. Werkt zonder root.
     */
    companion object {
        /** De bestandsnaam waar Junsun (MT8163/hcn) naar zoekt bij 'Logo' › zoeken en bij Lokale update. */
        const val JUNSUN_LOGO = "zxdzlogo.png"
    }

    /**
     * Opstartlogo zonder root of pc: maakt het Carro-logo in de exacte schermresolutie (PNG, JPG en 24-bit BMP)
     * en zet het in Download/Carro én in de hoofdmap van de opslag, waar fabrieksmenu's meestal zoeken.
     * Daarna kies je het in de auto-instellingen van de headunit bij 'Logo'.
     */
    suspend fun exportBootLogo(): Outcome = withContext(Dispatchers.IO) {
        try {
            val dm = context.resources.displayMetrics
            val w = maxOf(dm.widthPixels, dm.heightPixels)
            val h = minOf(dm.widthPixels, dm.heightPixels)
            val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            canvas.drawColor(android.graphics.Color.BLACK)
            val logo = androidx.core.content.ContextCompat.getDrawable(context, nl.carroautomotive.launcher.R.drawable.carro_logo)
                ?: error("logo ontbreekt")
            val lw = (w * 0.5f).toInt()
            val lh = (lw * logo.intrinsicHeight.toFloat() / logo.intrinsicWidth).toInt()
            logo.setBounds((w - lw) / 2, (h - lh) / 2, (w + lw) / 2, (h + lh) / 2)
            logo.draw(canvas)
            val base = "carro_logo_${w}x$h"
            val png = java.io.ByteArrayOutputStream().also { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
            val jpg = java.io.ByteArrayOutputStream().also { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it) }.toByteArray()
            val px = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
            val bmpBytes = Bmp.encode(px, w, h)
            // zxdzlogo.png: de naam waar Junsun (MT8163/hcn) naar zoekt bij 'Logo' › zoeken en bij Lokale update
            val files = listOf(JUNSUN_LOGO to png, "$base.png" to png, "$base.jpg" to jpg, "$base.bmp" to bmpBytes)
            files.forEach { (n, b) -> Privileged.saveToDownloads(context, n, mime(n), b) }
            // De logo-kiezer van de headunit start soms op een rare plek; schrijf daarom naar veel
            // gangbare mappen zodat je het bestand altijd ergens vindt.
            if (Build.VERSION.SDK_INT <= 28) runCatching {
                @Suppress("DEPRECATION")
                val sd = Environment.getExternalStorageDirectory()
                val dirs = listOf(
                    sd, File(sd, "Download"), File(sd, "Pictures"), File(sd, "DCIM"),
                    File(sd, "Logo"), File(sd, "logo"), File(sd, "Carro"),
                )
                dirs.forEach { d -> runCatching { d.mkdirs(); files.forEach { (n, b) -> File(d, n).writeBytes(b) } } }
            }
            Outcome.Done("Logo ($w×$h) opgeslagen als $JUNSUN_LOGO in de hoofdmap en in Download, Pictures, DCIM en Logo.")
        } catch (e: Exception) {
            Outcome.Failed("Logo maken mislukt: ${e.message}")
        }
    }

    private fun mime(name: String) = when {
        name.endsWith(".png") -> "image/png"
        name.endsWith(".jpg") -> "image/jpeg"
        else -> "image/bmp"
    }
}
