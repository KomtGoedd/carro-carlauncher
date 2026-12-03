package nl.carroautomotive.launcher.system

import android.app.Activity
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings

/** Leest de Home-situatie van het toestel uit en vraagt de standaard-launcher-rol aan. */
class HomeLaunchers(private val context: Context) {

    private val pm: PackageManager = context.packageManager
    val selfPackage: String = context.packageName
    val selfComponent: String = ComponentName(context, "nl.carroautomotive.launcher.MainActivity").flattenToShortString()

    private val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

    fun candidates(): List<HomeCandidate> =
        pm.queryIntentActivities(homeIntent, PackageManager.MATCH_ALL).map { ri ->
            val ai = ri.activityInfo.applicationInfo
            val pkg = ri.activityInfo.packageName
            val boot = pm.queryBroadcastReceivers(Intent(Intent.ACTION_BOOT_COMPLETED).setPackage(pkg), 0).isNotEmpty()
            HomeCandidate(
                packageName = pkg,
                activityName = ri.activityInfo.name,
                hasBootReceiver = boot,
                isPersistent = ai.flags and ApplicationInfo.FLAG_PERSISTENT != 0,
                usesSystemUid = ai.uid == Process.SYSTEM_UID,
            )
        }

    fun label(pkg: String): String = runCatching {
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    fun isDefaultHome(): Boolean {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) return rm.isRoleHeld(RoleManager.ROLE_HOME)
        }
        val ri = pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        return ri?.activityInfo?.packageName == selfPackage
    }

    /**
     * Vraagt de gebruiker Carro als standaard-startscherm te kiezen (zonder root).
     * Valt terug op de Home-instellingen als de ROM geen rol-dialoog heeft.
     */
    fun requestDefaultHome(activity: Activity, requestCode: Int) {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = activity.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                runCatching {
                    @Suppress("DEPRECATION")
                    activity.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), requestCode)
                    return
                }
            }
        }
        val fallbacks = listOf(
            Intent(Settings.ACTION_HOME_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (i in fallbacks) {
            if (runCatching { activity.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }
}
