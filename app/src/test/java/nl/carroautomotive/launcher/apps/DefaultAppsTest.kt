package nl.carroautomotive.launcher.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DefaultAppsTest {

    private val installed = listOf(
        "com.waze", "com.google.android.apps.maps", "com.spotify.music",
        "com.syu.bt", "com.syu.radio", "com.android.settings", "com.junsun.carsettings",
    )

    @Test
    fun `navigatie kiest Google Maps boven Waze als beide er zijn`() {
        assertEquals("com.google.android.apps.maps", DefaultApps.pick(DefaultApps.Role.NAVIGATION, installed))
    }

    @Test
    fun `muziek kiest Spotify`() {
        assertEquals("com.spotify.music", DefaultApps.pick(DefaultApps.Role.MUSIC, installed))
    }

    @Test
    fun `carro telefoon gaat voor de fabrieks-bluetooth-app`() {
        assertEquals(DefaultApps.CARRO_PHONE, DefaultApps.pick(DefaultApps.Role.PHONE, installed + DefaultApps.CARRO_PHONE))
    }

    @Test
    fun `fabrieks-apps voor telefoon en radio worden op trefwoord herkend`() {
        assertEquals("com.syu.bt", DefaultApps.pick(DefaultApps.Role.PHONE, installed))
        assertEquals("com.syu.radio", DefaultApps.pick(DefaultApps.Role.RADIO, installed))
    }

    @Test
    fun `auto-instellingen gaan voor Android-instellingen`() {
        assertEquals("com.junsun.carsettings", DefaultApps.pick(DefaultApps.Role.CAR_SETTINGS, installed))
    }

    @Test
    fun `geen match geeft null`() {
        assertNull(DefaultApps.pick(DefaultApps.Role.CAMERA, listOf("com.spotify.music")))
    }
}
