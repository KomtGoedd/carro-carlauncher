package nl.carroautomotive.launcher.system

/**
 * Een app die zich aanbiedt als Home-scherm (intent-categorie HOME).
 *
 * De drie vlaggen geven aan of het pakket méér doet dan alleen 'startscherm zijn'.
 * Op Chinese headunits zit fabriekslogica (MCU, CAN-bus, achteruitrijcamera) soms
 * in het launcher-pakket; zo'n pakket uitschakelen kan de auto-functies breken.
 */
data class HomeCandidate(
    val packageName: String,
    val activityName: String,
    val hasBootReceiver: Boolean = false,
    val isPersistent: Boolean = false,
    val usesSystemUid: Boolean = false,
) {
    val runsCarServices: Boolean get() = hasBootReceiver || isPersistent || usesSystemUid
}

data class KeptLauncher(val packageName: String, val reason: String)

data class TakeoverPlan(
    val selfPackage: String,
    val sdkInt: Int,
    val toDisable: List<String>,
    val kept: List<KeptLauncher>,
) {
    /** Shell-commando's (root of adb shell) om Carro de launcher te maken. */
    fun commands(selfComponent: String): List<String> = buildList {
        add(TakeoverPlanner.setHomeCommand(selfPackage, selfComponent, sdkInt))
        toDisable.forEach { add("pm disable-user --user 0 $it") }
    }
}

/**
 * Bepaalt — zonder Android-afhankelijkheden, dus volledig unit-testbaar — welke
 * bestaande launchers veilig uitgeschakeld kunnen worden.
 */
object TakeoverPlanner {

    /** Nooit uitschakelen: Android's eigen vangnet en de setup-flows. */
    private val protectedPackages = setOf(
        "com.android.settings",           // FallbackHome — tijdens opstarten/ontgrendelen
        "com.android.provision",
        "com.google.android.setupwizard",
        "com.android.tv.settings",
    )
    private val protectedFragments = listOf("setupwizard", "provision")

    private val packageNamePattern = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")

    fun isValidPackageName(name: String): Boolean = packageNamePattern.matches(name)

    fun plan(
        selfPackage: String,
        candidates: List<HomeCandidate>,
        sdkInt: Int,
        force: Boolean = false,
    ): TakeoverPlan {
        val disable = mutableListOf<String>()
        val kept = mutableListOf<KeptLauncher>()
        candidates
            .distinctBy { it.packageName }
            .filter { it.packageName != selfPackage }
            .filter { isValidPackageName(it.packageName) }
            .filterNot { c -> c.packageName in protectedPackages || protectedFragments.any { c.packageName.contains(it) } }
            .forEach { c ->
                if (c.runsCarServices && !force) {
                    kept += KeptLauncher(c.packageName, reasonFor(c))
                } else {
                    disable += c.packageName
                }
            }
        return TakeoverPlan(selfPackage, sdkInt, disable, kept)
    }

    fun setHomeCommand(selfPackage: String, selfComponent: String, sdkInt: Int): String =
        if (sdkInt >= 29) "cmd role add-role-holder --user 0 android.app.role.HOME $selfPackage"
        else "cmd package set-home-activity $selfComponent"

    fun restoreCommands(previouslyDisabled: List<String>): List<String> =
        previouslyDisabled.filter(::isValidPackageName).map { "pm enable $it" }

    private fun reasonFor(c: HomeCandidate): String = when {
        c.usesSystemUid -> "draait als systeemproces (mogelijk auto-/MCU-functies)"
        c.isPersistent -> "is een permanente systeemdienst"
        else -> "start mee bij het opstarten (mogelijk auto-functies)"
    }
}
