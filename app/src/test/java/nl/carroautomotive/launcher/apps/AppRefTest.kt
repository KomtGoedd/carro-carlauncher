package nl.carroautomotive.launcher.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppRefTest {

    @Test fun `pakket plus scherm wordt exact onthouden`() {
        val r = AppRef.parse("com.ts.MainUI/com.ts.radio.RadioActivity")!!
        assertEquals("com.ts.MainUI", r.pkg)
        assertEquals("com.ts.radio.RadioActivity", r.cls)
        assertEquals("com.ts.MainUI/com.ts.radio.RadioActivity", r.toString())
    }

    @Test fun `oude opslag zonder scherm blijft werken`() {
        val r = AppRef.parse("com.spotify.music")!!
        assertEquals("com.spotify.music", r.pkg)
        assertNull(r.cls)
        assertEquals("com.spotify.music", r.toString())
    }

    @Test fun `ongeldige of lege waarden`() {
        assertNull(AppRef.parse(""))
        assertNull(AppRef.parse(null))
        assertNull(AppRef.parse("com.ts.MainUI/"))
    }

    @Test fun `met scherm matcht alleen dat scherm, zonder scherm elk scherm van het pakket`() {
        val radio = AppRef.parse("com.ts.MainUI/com.ts.radio.RadioActivity")!!
        assertTrue(radio.matches("com.ts.MainUI", "com.ts.radio.RadioActivity"))
        assertFalse(radio.matches("com.ts.MainUI", "com.ts.bt.BtMainActivity"))
        assertTrue(AppRef.parse("com.ts.MainUI")!!.matches("com.ts.MainUI", "com.ts.bt.BtMainActivity"))
    }
}
