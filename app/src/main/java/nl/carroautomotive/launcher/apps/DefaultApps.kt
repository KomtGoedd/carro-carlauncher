package nl.carroautomotive.launcher.apps

/**
 * Kiest bij eerste start automatisch de juiste app voor elke tegel. Chinese headunits
 * hebben per fabrikant andere pakketnamen (com.syu.*, com.fyt.*, com.junsun.*, com.microntek.*),
 * dus naast bekende namen herkennen we op trefwoord. Alles is later aan te passen.
 */
object DefaultApps {

    /** Carro Telefoon zit in dezelfde installatie als de launcher. */
    const val CARRO_PHONE = "nl.carroautomotive.launcher"

    enum class Role { NAVIGATION, MUSIC, PHONE, RADIO, CAMERA, CAR_SETTINGS, VIDEO, BROWSER, CARPLAY }

    private val exact: Map<Role, List<String>> = mapOf(
        Role.NAVIGATION to listOf(
            "com.google.android.apps.maps", "com.waze", "com.sygic.aura", "com.tomtom.gplay.navapp",
            "com.here.app.maps", "net.osmand", "net.osmand.plus",
        ),
        Role.MUSIC to listOf(
            "com.spotify.music", "com.google.android.apps.youtube.music", "com.apple.android.music",
            "deezer.android.app", "com.aspiro.tidal", "com.syu.music", "com.microntek.music",
        ),
        Role.PHONE to listOf(CARRO_PHONE, "com.syu.bt", "com.microntek.bluetooth", "com.android.dialer", "com.google.android.dialer"),
        Role.RADIO to listOf("com.syu.radio", "com.microntek.radio"),
        Role.CAMERA to listOf("com.syu.camera360", "com.syu.dvr"),
        Role.CAR_SETTINGS to listOf("com.syu.carsettings", "com.microntek.settings"),
        Role.VIDEO to listOf("com.google.android.youtube", "com.syu.video", "com.microntek.media"),
        Role.BROWSER to listOf("com.android.chrome", "org.mozilla.firefox"),
        Role.CARPLAY to listOf("com.zjinnova.zlink"),
    )

    private val keywords: Map<Role, List<String>> = mapOf(
        Role.NAVIGATION to listOf("navi", "maps", "gps"),
        Role.MUSIC to listOf("music", "audio", "player"),
        Role.PHONE to listOf("bluetooth", ".bt", "dialer", "phone", "btphone"),
        Role.RADIO to listOf("radio", "fm"),
        Role.CAMERA to listOf("camera", "dvr", "avm", "360"),
        Role.CAR_SETTINGS to listOf("carsetting", "carset", "vehicle", "canbus", "factory"),
        Role.VIDEO to listOf("video", "movie"),
        Role.BROWSER to listOf("browser"),
        Role.CARPLAY to listOf("zlink", "cplink", "carplay", "autokit", "carlink"),
    )

    /** Een startbaar scherm zoals de launcher het ziet. */
    data class Candidate(val pkg: String, val cls: String, val label: String)

    /** Woorden in de app-naam (NL + EN), voor fabrieksschermen die allemaal in één pakket zitten. */
    private val labelWords: Map<Role, List<String>> = mapOf(
        Role.NAVIGATION to listOf("navi", "maps", "kaart"),
        Role.MUSIC to listOf("muziek", "music"),
        Role.PHONE to listOf("bluetooth", "telefoon", "phone", "bellen", "dialer"),
        Role.RADIO to listOf("radio"),
        Role.CAMERA to listOf("camera", "avm", "dvr", "achteruit"),
        Role.CAR_SETTINGS to listOf("auto-instel", "autoinstel", "auto instel", "car set", "carset", "vehicle", "voertuig", "car info", "canbus"),
        Role.VIDEO to listOf("video", "film"),
        Role.BROWSER to listOf("browser"),
        Role.CARPLAY to listOf("zlink", "cplink", "carplay", "autokit", "carlink"),
    )

    /**
     * Beste keuze als opslagwaarde voor [AppRef]: bekende app (pakket) > fabrieksscherm op naam
     * (pakket/scherm) > pakketnaam op trefwoord (pakket).
     */
    fun pickApp(role: Role, apps: List<Candidate>): String? {
        val pkgs = apps.map { it.pkg }.toSet()
        exact[role].orEmpty().firstOrNull { it in pkgs }?.let { return it }
        val words = labelWords[role].orEmpty()
        apps.filter { a -> words.any { a.label.lowercase().contains(it) } }
            .minByOrNull { it.label.length }
            ?.let { return AppRef(it.pkg, it.cls).toString() }
        return pick(role, pkgs)
    }

    fun pick(role: Role, installedPackages: Collection<String>): String? {
        exact[role].orEmpty().firstOrNull { it in installedPackages }?.let { return it }
        val words = keywords[role].orEmpty()
        return installedPackages
            .filter { pkg -> words.any { w -> pkg.lowercase().contains(w) } }
            .minByOrNull { it.length }
    }
}
