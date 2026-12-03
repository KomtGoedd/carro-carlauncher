package nl.carroautomotive.launcher.core

import android.content.SharedPreferences
import nl.carroautomotive.launcher.apps.DefaultApps
import org.junit.Assert.assertEquals
import org.junit.Test

/** Opslag die (zoals op sommige headunits) nooit wijzigingen meldt: de app moet tóch direct bijwerken. */
private class SilentPrefs : SharedPreferences {
    val map = HashMap<String, Any?>()
    override fun getAll() = map
    override fun getString(k: String, d: String?) = map[k] as? String ?: d
    @Suppress("UNCHECKED_CAST") override fun getStringSet(k: String, d: MutableSet<String>?) = map[k] as? MutableSet<String> ?: d
    override fun getInt(k: String, d: Int) = map[k] as? Int ?: d
    override fun getLong(k: String, d: Long) = map[k] as? Long ?: d
    override fun getFloat(k: String, d: Float) = map[k] as? Float ?: d
    override fun getBoolean(k: String, d: Boolean) = map[k] as? Boolean ?: d
    override fun contains(k: String) = k in map
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        val pending = HashMap<String, Any?>()
        override fun putString(k: String, v: String?) = apply { pending[k] = v }
        override fun putStringSet(k: String, v: MutableSet<String>?) = apply { pending[k] = v }
        override fun putInt(k: String, v: Int) = apply { pending[k] = v }
        override fun putLong(k: String, v: Long) = apply { pending[k] = v }
        override fun putFloat(k: String, v: Float) = apply { pending[k] = v }
        override fun putBoolean(k: String, v: Boolean) = apply { pending[k] = v }
        override fun remove(k: String) = apply { pending[k] = null }
        override fun clear() = apply { map.clear() }
        override fun commit(): Boolean { apply(); return true }
        override fun apply() { pending.forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v } }
    }
}

class PrefsTest {
    @Test fun `kleur, zoom, tegel en rol zijn direct zichtbaar, zonder herstart`() {
        val p = Prefs(SilentPrefs())
        p.setTheme("oceaan")
        p.setZoom(1.25f)
        p.setDock(1, "com.ts.MainUI/com.ts.radio.RadioActivity")
        p.setRoleApp(DefaultApps.Role.MUSIC, "com.spotify.music")
        p.setWidgets("quick,media,clock")
        p.setVolume(0.3f)
        val s = p.state.value
        assertEquals("oceaan", s.themeId)
        assertEquals(1.25f, s.zoom, 0.001f)
        assertEquals("com.ts.MainUI/com.ts.radio.RadioActivity", s.dock[1])
        assertEquals("com.spotify.music", s.roleApps[DefaultApps.Role.MUSIC])
        assertEquals("quick,media,clock", s.widgets)
        assertEquals(0.3f, s.soundVolume, 0.001f)
    }
}
