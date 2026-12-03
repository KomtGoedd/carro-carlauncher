package nl.carroautomotive.launcher.apps

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale

@Immutable
data class AppEntry(
    val packageName: String,
    val component: ComponentName,
    val label: String,
    val icon: ImageBitmap?,
)

/** Alle startbare apps, live bijgewerkt bij installeren/verwijderen. */
class AppRepository(private val context: Context) {

    private val pm = context.packageManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val iconPx = (64 * context.resources.displayMetrics.density).toInt().coerceIn(64, 192)
    private val iconCache = HashMap<String, ImageBitmap?>()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            i.data?.schemeSpecificPart?.let { synchronized(iconCache) { iconCache.keys.removeAll { k -> k.startsWith(it) } } }
            refresh()
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        context.registerReceiver(receiver, filter)
        refresh()
    }

    fun refresh() {
        scope.launch {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val collator = Collator.getInstance(Locale("nl", "NL"))
            val list = pm.queryIntentActivities(intent, 0)
                // eigen startscherm niet tonen, Dev Settings wél
                .filter { !(it.activityInfo.packageName == context.packageName && it.activityInfo.name.endsWith(".MainActivity")) }
                .map { ri ->
                    val cn = ComponentName(ri.activityInfo.packageName, ri.activityInfo.name)
                    AppEntry(
                        packageName = cn.packageName,
                        component = cn,
                        label = ri.loadLabel(pm).toString().trim(),
                        icon = iconFor(cn.flattenToShortString()) { ri.loadIcon(pm) },
                    )
                }
                .distinctBy { it.component }
                .sortedWith { a, b -> collator.compare(a.label, b.label) }
            _apps.value = list
        }
    }

    fun find(pkg: String?): AppEntry? = _apps.value.byPackage(pkg)

    fun installedPackages(): List<String> = _apps.value.map { it.packageName }

    /** Start-intent voor een opgeslagen keuze ([AppRef]): exact het gekozen scherm als dat bekend is. */
    fun launchIntent(ref: String): Intent? {
        val r = AppRef.parse(ref) ?: return null
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        r.cls?.let { cls ->
            val exact = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(ComponentName(r.pkg, cls)).addFlags(flags)
            if (exact.resolveActivity(pm) != null) return exact
        }
        return pm.getLaunchIntentForPackage(r.pkg)?.addFlags(flags)
    }

    fun appInfoIntent(pkg: String): Intent =
        Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(android.net.Uri.fromParts("package", pkg, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun isInstalled(ref: String): Boolean {
        val pkg = AppRef.parse(ref)?.pkg ?: return false
        return runCatching { pm.getPackageInfo(pkg, 0); true }.getOrDefault(false)
    }

    private fun iconFor(key: String, load: () -> android.graphics.drawable.Drawable?): ImageBitmap? =
        synchronized(iconCache) { iconCache[key] } ?: runCatching {
            val d = load() ?: return null
            val bmp = Bitmap.createBitmap(iconPx, iconPx, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, iconPx, iconPx)
            d.draw(Canvas(bmp))
            bmp.asImageBitmap()
        }.getOrNull().also { synchronized(iconCache) { iconCache[key] = it } }

    @Suppress("unused")
    private fun PackageManager.safeLabel(pkg: String) =
        runCatching { getApplicationLabel(getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
}

/**
 * App bij een opgeslagen pakketnaam. Carro's eigen pakket heeft twee apps (Telefoon en Dev Settings);
 * als tegel of rol betekent het altijd Carro Telefoon.
 */
fun List<AppEntry>.byPackage(ref: String?): AppEntry? {
    val r = AppRef.parse(ref) ?: return null
    r.cls?.let { cls -> firstOrNull { it.packageName == r.pkg && it.component.className == cls }?.let { return it } }
    val matches = filter { it.packageName == r.pkg }
    return matches.firstOrNull { it.component.className.endsWith(".PhoneActivity") } ?: matches.firstOrNull()
}
