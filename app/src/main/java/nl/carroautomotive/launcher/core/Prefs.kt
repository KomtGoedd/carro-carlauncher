package nl.carroautomotive.launcher.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nl.carroautomotive.launcher.apps.DefaultApps

/** Alle gebruikersinstellingen, als observeerbare snapshot. */
data class LauncherSettings(
    val setupDone: Boolean = false,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.7f,
    val hapticsEnabled: Boolean = true,
    val immersive: Boolean = false,
    val carPlayAutoLaunch: Boolean = true,
    val autoResume: Boolean = true,
    val btAudioKeepAlive: Boolean = true,
    /** Zoom (1.0–1.4); 0 = automatisch op basis van het scherm. */
    val zoom: Float = 0f,
    val themeId: String = "carro",
    val widgets: String? = null,
    val light: Boolean = false,
    val perf: String? = null,
    /** Pakketten die uit de app-lade verborgen zijn. */
    val hiddenApps: Set<String> = emptySet(),
    /** Volledig Carro-belscherm op vendor-firmware zonder Telecom (Jancar/Podofo). */
    val podofoMode: Boolean = false,
    /** Carro-beltoon als systeembeltoon (Jancar/Podofo speelt die zelf af bij een inkomend gesprek). */
    val carroRingtone: Boolean = true,
    /** Belgeluiden: 'verbonden' en 'opgehangen'. */
    val callSounds: Boolean = true,
    val roleApps: Map<DefaultApps.Role, String> = emptyMap(),
    val dock: List<String?> = List(Prefs.DOCK_SIZE) { null },
    val disabledLaunchers: List<String> = emptyList(),
    val bootAnimTarget: String? = null,
    val bootAnimMethod: String? = null,
)

class Prefs(private val sp: SharedPreferences) {

    constructor(context: Context) : this(context.getSharedPreferences("carro_launcher", Context.MODE_PRIVATE))
    private val _state = MutableStateFlow(read())
    val state: StateFlow<LauncherSettings> = _state.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> _state.value = read() }

    init {
        sp.registerOnSharedPreferenceChangeListener(listener)
    }

    /**
     * Schrijven én direct doorgeven. We wachten niet op de wijzigingsmelding van Android: die blijft op
     * sommige headunits uit, waardoor kleuren en tegels pas na een herstart veranderden.
     */
    private fun write(block: (SharedPreferences.Editor) -> Unit) {
        val e = sp.edit()
        block(e)
        e.apply()
        _state.value = read()
    }

    private fun read() = LauncherSettings(
        setupDone = sp.getBoolean(K_SETUP, false),
        soundEnabled = sp.getBoolean(K_SOUND, true),
        soundVolume = sp.getFloat(K_VOLUME, 0.7f),
        hapticsEnabled = sp.getBoolean(K_HAPTICS, true),
        immersive = sp.getBoolean(K_IMMERSIVE, false),
        carPlayAutoLaunch = sp.getBoolean(K_CARPLAY_AUTO, true),
        autoResume = sp.getBoolean(K_AUTO_RESUME, true),
        btAudioKeepAlive = sp.getBoolean(K_BT_KEEPALIVE, true),
        zoom = sp.getFloat(K_ZOOM, 0f),
        themeId = sp.getString(K_THEME, "carro") ?: "carro",
        widgets = sp.getString(K_WIDGETS, null),
        light = sp.getBoolean(K_LIGHT, false),
        perf = sp.getString(K_PERF, null),
        hiddenApps = sp.getStringSet(K_HIDDEN, emptySet())?.toSet() ?: emptySet(),
        podofoMode = sp.getBoolean(K_PODOFO, false),
        carroRingtone = sp.getBoolean(K_RINGTONE, true),
        callSounds = sp.getBoolean(K_CALL_SOUNDS, true),
        roleApps = DefaultApps.Role.entries.mapNotNull { r -> sp.getString(roleKey(r), null)?.takeIf { it.isNotEmpty() }?.let { r to it } }.toMap(),
        dock = List(DOCK_SIZE) { i -> sp.getString("dock_$i", null)?.takeIf { it.isNotEmpty() } },
        disabledLaunchers = sp.getString(K_DISABLED, "").orEmpty().split(',').filter { it.isNotBlank() },
        bootAnimTarget = sp.getString(K_BOOT_TARGET, null),
        bootAnimMethod = sp.getString(K_BOOT_METHOD, null),
    )

    fun setSetupDone(v: Boolean) = write { it.putBoolean(K_SETUP, v) }
    fun setSound(v: Boolean) = write { it.putBoolean(K_SOUND, v) }
    fun setVolume(v: Float) = write { it.putFloat(K_VOLUME, v.coerceIn(0f, 1f)) }
    fun setHaptics(v: Boolean) = write { it.putBoolean(K_HAPTICS, v) }
    fun setImmersive(v: Boolean) = write { it.putBoolean(K_IMMERSIVE, v) }
    fun setCarPlayAutoLaunch(v: Boolean) = write { it.putBoolean(K_CARPLAY_AUTO, v) }
    fun setAutoResume(v: Boolean) = write { it.putBoolean(K_AUTO_RESUME, v) }
    fun setBtAudioKeepAlive(v: Boolean) = write { it.putBoolean(K_BT_KEEPALIVE, v) }
    fun setZoom(v: Float) = write { it.putFloat(K_ZOOM, v) }
    fun setTheme(id: String) = write { it.putString(K_THEME, id) }
    fun setWidgets(v: String) = write { it.putString(K_WIDGETS, v) }
    fun setLight(v: Boolean) = write { it.putBoolean(K_LIGHT, v) }
    fun setPerf(id: String) = write { it.putString(K_PERF, id) }
    fun setPodofoMode(v: Boolean) = write { it.putBoolean(K_PODOFO, v) }
    fun setCarroRingtone(v: Boolean) = write { it.putBoolean(K_RINGTONE, v) }
    fun setCallSounds(v: Boolean) = write { it.putBoolean(K_CALL_SOUNDS, v) }

    /** De beltoon van vóór Carro, om terug te kunnen zetten (geen deel van de UI-snapshot). */
    var savedRingtone: String?
        get() = sp.getString(K_SAVED_RINGTONE, null)
        set(v) { sp.edit().putString(K_SAVED_RINGTONE, v).apply() }
    fun setAppHidden(pkg: String, hidden: Boolean) = write {
        val cur = state.value.hiddenApps.toMutableSet()
        if (hidden) cur.add(pkg) else cur.remove(pkg)
        it.putStringSet(K_HIDDEN, cur)
    }

    /** Indeling (dock + standaard-apps) wissen; bij de volgende start wordt alles opnieuw automatisch gekozen. */
    fun resetLayout() = write { e ->
        DefaultApps.Role.entries.forEach { e.remove(roleKey(it)) }
        repeat(DOCK_SIZE) { e.remove("dock_$it") }
    }
    /** `null` = bewust leeg (wordt niet opnieuw automatisch ingevuld). */
    fun setRoleApp(role: DefaultApps.Role, pkg: String?) = write { it.putString(roleKey(role), pkg.orEmpty()) }
    fun setDock(index: Int, pkg: String?) = write { it.putString("dock_$index", pkg.orEmpty()) }
    fun hasDockSlot(index: Int) = sp.contains("dock_$index")
    fun hasRole(role: DefaultApps.Role) = sp.contains(roleKey(role))

    /** True de eerste keer voor deze sleutel (voor eenmalige migraties na een update). */
    fun firstTime(key: String): Boolean {
        if (sp.getBoolean("once_$key", false)) return false
        write { it.putBoolean("once_$key", true) }
        return true
    }

    fun setDisabledLaunchers(pkgs: List<String>) = write { it.putString(K_DISABLED, pkgs.distinct().joinToString(",")) }
    fun setBootAnim(method: String?, target: String?) =
        write { it.putString(K_BOOT_METHOD, method).putString(K_BOOT_TARGET, target) }

    private fun roleKey(r: DefaultApps.Role) = "role_${r.name.lowercase()}"

    companion object {
        const val DOCK_SIZE = 5
        private const val K_SETUP = "setup_done"
        private const val K_SOUND = "sound"
        private const val K_VOLUME = "sound_volume"
        private const val K_HAPTICS = "haptics"
        private const val K_IMMERSIVE = "immersive"
        private const val K_CARPLAY_AUTO = "carplay_auto_launch"
        private const val K_AUTO_RESUME = "music_auto_resume"
        private const val K_BT_KEEPALIVE = "bt_audio_keepalive"
        private const val K_ZOOM = "ui_zoom"
        private const val K_THEME = "ui_theme"
        private const val K_WIDGETS = "home_widgets"
        private const val K_LIGHT = "ui_light"
        private const val K_PERF = "ui_perf"
        private const val K_HIDDEN = "hidden_apps"
        private const val K_PODOFO = "podofo_mode"
        private const val K_RINGTONE = "carro_ringtone"
        private const val K_CALL_SOUNDS = "call_sounds"
        private const val K_SAVED_RINGTONE = "saved_ringtone"
        private const val K_DISABLED = "disabled_launchers"
        private const val K_BOOT_TARGET = "boot_target"
        private const val K_BOOT_METHOD = "boot_method"
    }
}
