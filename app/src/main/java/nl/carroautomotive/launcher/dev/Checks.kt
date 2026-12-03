package nl.carroautomotive.launcher.dev

import android.Manifest
import android.app.ActivityManager
import android.app.role.RoleManager
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.Settings
import nl.carroautomotive.launcher.CarroApp
import nl.carroautomotive.launcher.apps.DefaultApps
import nl.carroautomotive.launcher.carplay.PhoneProjection
import nl.carroautomotive.launcher.media.CarroMediaListener
import nl.carroautomotive.launcher.system.BootAnimationPlanner
import nl.carroautomotive.launcher.system.Privileged
import nl.carroautomotive.launcher.system.Privileged.Table
import nl.carroautomotive.launcher.system.RootShell
import nl.carroautomotive.launcher.system.TakeoverPlanner
import nl.carroautomotive.launcher.dev.Check.Diagnosis
import nl.carroautomotive.launcher.dev.Check.Fix
import nl.carroautomotive.launcher.dev.Check.Status

/** De standaard-set automatische probleemoplossers voor een headunit. */
fun standardChecks(app: CarroApp, p: Privileged): List<Check> = listOf(
    DefaultHomeCheck(app),
    OldLauncherCheck(app),
    CarPlayAppCheck(app),
    CarPlayBackgroundCheck(app),
    MediaAccessCheck(app),
    LocationCheck(app, p),
    BluetoothCheck(app),
    PhoneCheck(app, p),
    NetworkCheck(app),
    AutoTimeCheck(p),
    StorageCheck(app),
    MemoryCheck(app),
    AnimationCheck(p),
    BootAnimationCheck(app),
)

private fun settingsIntent(action: String) = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
private fun appDetails(ctx: Context, pkg: String = ctx.packageName) =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", pkg, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

// ------------------------------------------------------------------------------- startscherm

class DefaultHomeCheck(private val app: CarroApp) : Check {
    override val id = "home"
    override val title = "Carro is het startscherm"
    override suspend fun diagnose() =
        if (app.system.home.isDefaultHome()) Diagnosis(Status.OK, "Home-knop gaat naar Carro.")
        else Diagnosis(Status.FAIL, "Een andere launcher is standaard. De Home-knop gaat niet naar Carro.", fixable = true)

    override suspend fun fix(): Fix {
        val home = app.system.home
        val cmd = TakeoverPlanner.setHomeCommand(home.selfPackage, home.selfComponent, Build.VERSION.SDK_INT)
        if (RootShell.isRootAvailable() && RootShell.run(listOf(cmd)).ok) return Fix.Fixed("Carro als startscherm ingesteld.")
        val intent = if (Build.VERSION.SDK_INT >= 29) {
            app.getSystemService(RoleManager::class.java)?.takeIf { it.isRoleAvailable(RoleManager.ROLE_HOME) }
                ?.createRequestRoleIntent(RoleManager.ROLE_HOME)
        } else null
        return Fix.NeedsUser("Kies Carro als standaard-startscherm.", intent ?: settingsIntent(Settings.ACTION_HOME_SETTINGS))
    }
}

class OldLauncherCheck(private val app: CarroApp) : Check {
    override val id = "old_launcher"
    override val title = "Oude launcher uitgeschakeld"
    override suspend fun diagnose(): Diagnosis {
        val plan = app.system.previewTakeover()
        if (plan.toDisable.isEmpty()) {
            val kept = plan.kept.joinToString { app.system.home.label(it.packageName) }
            return Diagnosis(Status.OK, if (kept.isEmpty()) "Geen andere launchers actief." else "Alleen $kept blijft aan (autofuncties).")
        }
        val names = plan.toDisable.joinToString { app.system.home.label(it) }
        val wasDisabled = app.prefs.state.value.disabledLaunchers.any { it in plan.toDisable }
        return Diagnosis(
            Status.WARN,
            if (wasDisabled) "$names is weer actief (bijv. na een firmware-update)." else "$names is nog actief.",
            fixable = true,
        )
    }
    override suspend fun fix() = when (val o = app.system.takeOver()) {
        is nl.carroautomotive.launcher.system.SystemActions.Outcome.Failed -> Fix.Failed(o.message)
        else -> Fix.Fixed("Oude launcher uitgeschakeld.")
    }
}

// ------------------------------------------------------------------------------- CarPlay

class CarPlayAppCheck(private val app: CarroApp) : Check {
    override val id = "carplay_app"
    override val title = "CarPlay-app (ZLink/CPLink)"
    private fun chosen() = app.prefs.state.value.roleApps[DefaultApps.Role.CARPLAY]?.takeIf { app.apps.isInstalled(it) }?.let { nl.carroautomotive.launcher.apps.AppRef.parse(it)?.pkg }
    private fun detected() = PhoneProjection.candidates(app.apps.apps.value.map { it.packageName to it.label }).firstOrNull()

    override suspend fun diagnose(): Diagnosis {
        chosen()?.let { return Diagnosis(Status.OK, "${app.system.home.label(it)} is gekoppeld aan de CarPlay-tegel.") }
        detected()?.let { return Diagnosis(Status.WARN, "${app.system.home.label(it)} gevonden maar nog niet gekoppeld.", fixable = true) }
        return Diagnosis(Status.FAIL, "Geen CarPlay-app gevonden. Installeer ZLink of CPLink (meestal meegeleverd met de unit of dongle).")
    }
    override suspend fun fix(): Fix {
        val pkg = detected() ?: return Fix.Failed("Geen CarPlay-app geïnstalleerd.")
        app.prefs.setRoleApp(DefaultApps.Role.CARPLAY, pkg)
        return Fix.Fixed("${app.system.home.label(pkg)} gekoppeld.")
    }
}

/** ZLink/CPLink moet op de achtergrond mogen blijven draaien, anders valt draadloos CarPlay weg. */
class CarPlayBackgroundCheck(private val app: CarroApp) : Check {
    override val id = "carplay_battery"
    override val title = "CarPlay blijft actief op de achtergrond"
    private fun pkg() = app.prefs.state.value.roleApps[DefaultApps.Role.CARPLAY]?.takeIf { app.apps.isInstalled(it) }?.let { nl.carroautomotive.launcher.apps.AppRef.parse(it)?.pkg }

    override suspend fun diagnose(): Diagnosis {
        val pkg = pkg() ?: return Diagnosis(Status.SKIPPED, "Eerst een CarPlay-app koppelen.")
        val pm = app.getSystemService(PowerManager::class.java)
        return if (pm?.isIgnoringBatteryOptimizations(pkg) == true) Diagnosis(Status.OK, "Uitgezonderd van energiebesparing.")
        else Diagnosis(Status.WARN, "Android kan ${app.system.home.label(pkg)} afsluiten om energie te sparen; draadloos CarPlay kan dan wegvallen.", fixable = true)
    }
    override suspend fun fix(): Fix {
        val pkg = pkg() ?: return Fix.Failed("Geen CarPlay-app.")
        if (TakeoverPlanner.isValidPackageName(pkg) && RootShell.isRootAvailable() &&
            RootShell.run(listOf("dumpsys deviceidle whitelist +$pkg")).ok
        ) return Fix.Fixed("Uitgezonderd van energiebesparing.")
        return Fix.NeedsUser("Zet energiebesparing uit voor deze app (Batterij › Niet optimaliseren).", appDetails(app, pkg))
    }
}

// ------------------------------------------------------------------------------- rechten

class MediaAccessCheck(private val app: CarroApp) : Check {
    override val id = "media"
    override val title = "Muziekbediening op het startscherm"
    override suspend fun diagnose() =
        if (app.media.hasAccess()) Diagnosis(Status.OK, "Carro mag de muziekspeler bedienen.")
        else Diagnosis(Status.FAIL, "Geen toegang: de muziekkaart blijft leeg.", fixable = true)

    override suspend fun fix(): Fix {
        val comp = ComponentName(app, CarroMediaListener::class.java).flattenToString()
        if (RootShell.isRootAvailable() && RootShell.run(listOf("cmd notification allow_listener $comp")).ok) {
            app.media.start()
            return Fix.Fixed("Toegang gegeven.")
        }
        return Fix.NeedsUser("Zet 'Carro — Nu speelt' aan bij Meldingstoegang.", settingsIntent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
}

class LocationCheck(private val app: CarroApp, private val p: Privileged) : Check {
    override val id = "location"
    override val title = "GPS voor snelheid en navigatie"
    private fun granted() = app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    private fun gpsOn() = runCatching { app.getSystemService(LocationManager::class.java)?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true }.getOrDefault(false)

    override suspend fun diagnose() = when {
        !gpsOn() -> Diagnosis(Status.FAIL, "Locatie staat uit op de headunit. Navigatie werkt dan ook niet goed.", fixable = true)
        !granted() -> Diagnosis(Status.WARN, "Carro mag de locatie niet gebruiken: geen snelheid op het startscherm.", fixable = true)
        else -> Diagnosis(Status.OK, "GPS aan en toegestaan.")
    }
    override suspend fun fix(): Fix {
        if (!gpsOn() && !p.put(Table.SECURE, "location_mode", "3")) {
            return Fix.NeedsUser("Zet Locatie aan.", settingsIntent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        }
        if (!granted() && !p.root("pm grant ${app.packageName} android.permission.ACCESS_FINE_LOCATION")) {
            return Fix.NeedsUser("Sta Locatie toe voor Carro.", appDetails(app))
        }
        app.drive.start()
        return Fix.Fixed("GPS ingeschakeld.")
    }
}

// ------------------------------------------------------------------------------- verbindingen

class BluetoothCheck(private val app: CarroApp) : Check {
    override val id = "bluetooth"
    override val title = "Bluetooth (bellen en draadloos CarPlay)"
    private fun on() = runCatching { app.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true }.getOrDefault(false)
    override suspend fun diagnose() =
        if (on()) Diagnosis(Status.OK, "Bluetooth staat aan.")
        else Diagnosis(Status.FAIL, "Bluetooth staat uit: bellen en draadloos CarPlay werken niet.", fixable = true)
    override suspend fun fix(): Fix =
        if (RootShell.isRootAvailable() && RootShell.run(listOf("svc bluetooth enable")).ok) Fix.Fixed("Bluetooth ingeschakeld.")
        else Fix.NeedsUser("Zet Bluetooth aan.", settingsIntent(Settings.ACTION_BLUETOOTH_SETTINGS))
}

class NetworkCheck(private val app: CarroApp) : Check {
    override val id = "network"
    override val title = "Internetverbinding"
    override suspend fun diagnose(): Diagnosis {
        val cm = app.getSystemService(ConnectivityManager::class.java)
        val caps = runCatching { cm?.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
        return when {
            caps == null -> Diagnosis(Status.WARN, "Geen internet. Verbind met wifi/hotspot van de telefoon (nodig voor kaarten en streaming).", fixable = true)
            !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) -> Diagnosis(Status.WARN, "Verbonden, maar internet reageert niet (inlogpagina of geen bundel?).", fixable = true)
            else -> Diagnosis(Status.OK, if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) "Online via wifi." else "Online.")
        }
    }
    override suspend fun fix(): Fix {
        if (RootShell.isRootAvailable()) {
            RootShell.run(listOf("svc wifi disable", "sleep 2", "svc wifi enable"))
            return Fix.Fixed("Wifi herstart; verbinding wordt opnieuw opgebouwd.")
        }
        return Fix.NeedsUser("Kies een wifi-netwerk of hotspot.", settingsIntent(Settings.ACTION_WIFI_SETTINGS))
    }
}

class AutoTimeCheck(private val p: Privileged) : Check {
    override val id = "time"
    override val title = "Automatische tijd en tijdzone"
    override suspend fun diagnose(): Diagnosis {
        val auto = p.get(Table.GLOBAL, "auto_time") != "0"
        val zone = p.get(Table.GLOBAL, "auto_time_zone") != "0"
        return if (auto && zone) Diagnosis(Status.OK, "Tijd wordt automatisch gezet.")
        else Diagnosis(Status.WARN, "Tijd staat handmatig: klok loopt na een accu-loskoppeling verkeerd en HTTPS kan falen.", fixable = true)
    }
    override suspend fun fix(): Fix =
        if (p.put(Table.GLOBAL, "auto_time", "1") && p.put(Table.GLOBAL, "auto_time_zone", "1")) Fix.Fixed("Automatische tijd aan.")
        else Fix.NeedsUser("Zet 'Automatische datum en tijd' aan.", settingsIntent(Settings.ACTION_DATE_SETTINGS))
}

// ------------------------------------------------------------------------------- prestaties

class StorageCheck(private val app: CarroApp) : Check {
    override val id = "storage"
    override val title = "Opslagruimte"
    private fun freeMb() = StatFs(Environment.getDataDirectory().path).availableBytes / (1024 * 1024)
    override suspend fun diagnose(): Diagnosis {
        val mb = freeMb()
        return when {
            mb < 300 -> Diagnosis(Status.FAIL, "Nog maar $mb MB vrij: apps en updates kunnen vastlopen.", fixable = true)
            mb < 1024 -> Diagnosis(Status.WARN, "$mb MB vrij; ruim app-caches op.", fixable = true)
            else -> Diagnosis(Status.OK, "${mb / 1024} GB vrij.")
        }
    }
    override suspend fun fix(): Fix {
        if (RootShell.isRootAvailable() && RootShell.run(listOf("pm trim-caches 64G")).ok) return Fix.Fixed("App-caches opgeruimd (${freeMb()} MB vrij).")
        return Fix.NeedsUser("Ruim opslag op.", settingsIntent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
    }
}

class MemoryCheck(private val app: CarroApp) : Check {
    override val id = "memory"
    override val title = "Werkgeheugen"
    private val am get() = app.getSystemService(ActivityManager::class.java)
    private fun info() = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    override suspend fun diagnose(): Diagnosis {
        val i = info()
        val pct = (i.availMem * 100 / i.totalMem.coerceAtLeast(1)).toInt()
        return when {
            i.lowMemory || pct < 10 -> Diagnosis(Status.FAIL, "Geheugen bijna vol ($pct% vrij): haperende muziek/CarPlay.", fixable = true)
            pct < 20 -> Diagnosis(Status.WARN, "$pct% geheugen vrij.", fixable = true)
            else -> Diagnosis(Status.OK, "$pct% vrij van ${i.totalMem / (1024 * 1024)} MB.")
        }
    }
    override suspend fun fix(): Fix {
        val keep = buildSet {
            add(app.packageName)
            app.prefs.state.value.roleApps.values.forEach { add(it) } // navigatie, muziek, CarPlay blijven draaien
        }
        val before = info().availMem
        val pm = app.packageManager
        pm.getInstalledApplications(0)
            .filter { it.packageName !in keep && (it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 }
            .forEach { runCatching { am.killBackgroundProcesses(it.packageName) } }
        val freed = (info().availMem - before).coerceAtLeast(0) / (1024 * 1024)
        return Fix.Fixed("Achtergrond-apps gesloten ($freed MB vrijgemaakt).")
    }
}

class AnimationCheck(private val p: Privileged) : Check {
    override val id = "animations"
    override val title = "Systeemanimaties"
    private val keys = listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
    override suspend fun diagnose(): Diagnosis {
        val off = keys.any { p.get(Table.GLOBAL, it)?.toFloatOrNull() == 0f }
        return if (off) Diagnosis(Status.WARN, "Animaties staan uit in de ontwikkelaarsopties: Carro oogt dan schokkerig.", fixable = true)
        else Diagnosis(Status.OK, "Animaties staan aan.")
    }
    override suspend fun fix(): Fix =
        if (keys.all { p.put(Table.GLOBAL, it, "1.0") }) Fix.Fixed("Animaties weer aan.")
        else Fix.NeedsUser("Zet de animatieschalen op 1x.", settingsIntent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
}

class BootAnimationCheck(private val app: CarroApp) : Check {
    override val id = "bootanim"
    override val title = "Carro-opstartanimatie"
    override suspend fun diagnose(): Diagnosis {
        val target = app.prefs.state.value.bootAnimTarget
            ?: return Diagnosis(Status.SKIPPED, "Niet geïnstalleerd (vereist root). Opstartlogo kan via het fabrieksmenu.")
        if (!RootShell.isRootAvailable()) return Diagnosis(Status.SKIPPED, "Root niet beschikbaar om te controleren.")
        val path = if (app.prefs.state.value.bootAnimMethod == BootAnimationPlanner.Method.MAGISK_MODULE.name)
            "/data/adb/modules/${BootAnimationPlanner.MODULE_ID}" else target
        val present = RootShell.run(listOf("[ -e $path ] && echo YES")).output.contains("YES")
        return if (present) Diagnosis(Status.OK, "Aanwezig.")
        else Diagnosis(Status.WARN, "Verdwenen (waarschijnlijk door een firmware-update).", fixable = true)
    }
    override suspend fun fix() = when (val o = app.system.installBootAnimation()) {
        is nl.carroautomotive.launcher.system.SystemActions.Outcome.Failed -> Fix.Failed(o.message)
        else -> Fix.Fixed("Opnieuw geïnstalleerd.")
    }
}

// ------------------------------------------------------------------------------- Carro Telefoon

class PhoneCheck(private val app: CarroApp, private val p: Privileged) : Check {
    override val id = "phone"
    override val title = "Bellen via Carro Telefoon"
    private val perms = listOf(
        Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG,
        Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE,
    )

    override suspend fun diagnose(): Diagnosis {
        val s = app.phone.computeStatus()
        return when {
            !s.contactsAllowed || !s.callLogAllowed || !s.canCall ->
                Diagnosis(Status.FAIL, "Carro Telefoon mist toegang tot contacten, oproepen of bellen.", fixable = true)
            s.route == nl.carroautomotive.launcher.phone.CallRoute.HFP ->
                Diagnosis(Status.OK, "Carro bestuurt de Bluetooth-belfunctie direct (${app.phone.hfp.probe()}).")
            !s.isDefaultDialer ->
                Diagnosis(Status.WARN, "Carro is niet de standaard telefoon-app: gesprekken tonen het fabrieksscherm.", fixable = true)
            s.route == nl.carroautomotive.launcher.phone.CallRoute.ANDROID ->
                Diagnosis(Status.OK, "Gesprekken lopen via Carro (${s.btPhoneAccounts} Bluetooth-telefoon actief).")
            s.vendor != null ->
                Diagnosis(Status.WARN, "Geen Bluetooth-telefoon bij Android gemeld. Is er een telefoon verbonden? Zo niet, dan belt Carro via ${s.vendor.pkg}.")
            else -> Diagnosis(Status.WARN, "Geen telefoon verbonden en geen Bluetooth-app van de headunit gevonden.")
        }
    }

    override suspend fun fix(): Fix {
        val pkg = app.packageName
        val missing = perms.filter { app.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty() && !p.root(*missing.map { "pm grant $pkg $it" }.toTypedArray())) {
            return Fix.NeedsUser("Geef Telefoon de toestemmingen Contacten, Oproeplijst en Telefoon.", appDetails(app))
        }
        if (!app.phone.isDefaultDialer()) {
            val cmd = if (android.os.Build.VERSION.SDK_INT >= 29) "cmd role add-role-holder android.app.role.DIALER $pkg" else "telecom set-default-dialer $pkg"
            if (!p.root(cmd) || !app.phone.isDefaultDialer()) {
                val i = app.phone.dialerRoleIntent()?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ?: settingsIntent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                return Fix.NeedsUser("Kies Carro als standaard telefoon-app.", i)
            }
        }
        app.phone.refresh()
        return Fix.Fixed("Carro Telefoon is ingesteld.")
    }
}
