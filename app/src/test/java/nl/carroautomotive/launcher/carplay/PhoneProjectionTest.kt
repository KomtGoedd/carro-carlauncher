package nl.carroautomotive.launcher.carplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneProjectionTest {

    @Test
    fun `apple-usb is een iPhone`() {
        assertEquals(PhoneProjection.Phone.IPHONE, PhoneProjection.classifyUsb(vendorId = 0x05AC, productId = 0x12A8))
    }

    @Test
    fun `bekende android-merken en accessory-modus zijn Android`() {
        assertEquals(PhoneProjection.Phone.ANDROID, PhoneProjection.classifyUsb(0x04E8, 0x6860)) // Samsung
        assertEquals(PhoneProjection.Phone.ANDROID, PhoneProjection.classifyUsb(0x18D1, 0x2D01)) // AOA
    }

    @Test
    fun `usb-stick of dongle is geen telefoon`() {
        assertNull(PhoneProjection.classifyUsb(0x0781, 0x5567)) // SanDisk
    }

    @Test
    fun `carplay-apps worden herkend op pakketnaam of naam`() {
        val apps = listOf(
            "com.spotify.music" to "Spotify",
            "com.zjinnova.zlink" to "ZLink",
            "com.example.cpl" to "CPLink",
        )
        assertEquals(listOf("com.zjinnova.zlink", "com.example.cpl"), PhoneProjection.candidates(apps))
    }

    @Test
    fun `android auto op de telefoon zelf telt niet`() {
        assertEquals(emptyList<String>(), PhoneProjection.candidates(listOf("com.google.android.projection.gearhead" to "Android Auto")))
    }
}
