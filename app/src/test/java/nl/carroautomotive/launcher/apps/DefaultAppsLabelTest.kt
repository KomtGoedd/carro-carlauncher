package nl.carroautomotive.launcher.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Junsun: radio, bluetooth, camera, ... zijn schermen binnen één systeem-app (com.ts.MainUI). */
class DefaultAppsLabelTest {

    private val ts = "com.ts.MainUI"
    private val junsun = listOf(
        DefaultApps.Candidate(ts, "com.ts.main.navi.NaviMainActivity", "Navigatie"),
        DefaultApps.Candidate(ts, "com.ts.radio.RadioActivity", "Radio"),
        DefaultApps.Candidate(ts, "com.ts.bt.BtMainActivity", "Bluetooth"),
        DefaultApps.Candidate(ts, "com.ts.avm.AvmActivity", "360° camera"),
        DefaultApps.Candidate(ts, "com.ts.set.CarSetActivity", "Auto-instellingen"),
        DefaultApps.Candidate(ts, "com.ts.video.VideoActivity", "Video"),
        DefaultApps.Candidate(ts, "com.ts.music.MusicActivity", "Muziek"),
        DefaultApps.Candidate("com.android.settings", "com.android.settings.Settings", "Instellingen"),
    )

    @Test fun `radio, camera, auto en video worden per scherm gekozen`() {
        assertEquals("$ts/com.ts.radio.RadioActivity", DefaultApps.pickApp(DefaultApps.Role.RADIO, junsun))
        assertEquals("$ts/com.ts.avm.AvmActivity", DefaultApps.pickApp(DefaultApps.Role.CAMERA, junsun))
        assertEquals("$ts/com.ts.set.CarSetActivity", DefaultApps.pickApp(DefaultApps.Role.CAR_SETTINGS, junsun))
        assertEquals("$ts/com.ts.video.VideoActivity", DefaultApps.pickApp(DefaultApps.Role.VIDEO, junsun))
    }

    @Test fun `bekende apps gaan voor fabrieksschermen`() {
        val withMaps = junsun + DefaultApps.Candidate("com.google.android.apps.maps", "com.google.android.maps.MapsActivity", "Maps")
        assertEquals("com.google.android.apps.maps", DefaultApps.pickApp(DefaultApps.Role.NAVIGATION, withMaps))
        assertEquals("$ts/com.ts.main.navi.NaviMainActivity", DefaultApps.pickApp(DefaultApps.Role.NAVIGATION, junsun))
    }

    @Test fun `carro telefoon gaat voor bluetooth van de fabriek`() {
        val withCarro = junsun + DefaultApps.Candidate(DefaultApps.CARRO_PHONE, "nl.carroautomotive.launcher.phone.PhoneActivity", "Telefoon")
        assertEquals(DefaultApps.CARRO_PHONE, DefaultApps.pickApp(DefaultApps.Role.PHONE, withCarro))
        assertEquals("$ts/com.ts.bt.BtMainActivity", DefaultApps.pickApp(DefaultApps.Role.PHONE, junsun))
    }

    @Test fun `algemene android-instellingen zijn geen auto-instellingen`() =
        assertNull(DefaultApps.pickApp(DefaultApps.Role.CAR_SETTINGS, junsun.filter { it.cls != "com.ts.set.CarSetActivity" }))
}
