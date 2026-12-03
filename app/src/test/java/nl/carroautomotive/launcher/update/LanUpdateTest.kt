package nl.carroautomotive.launcher.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanUpdateTest {
    private val sha = "b".repeat(64)

    @Test fun `aankondiging van de pc herkennen`() {
        assertEquals("http://192.168.1.20:8765/update.json", LanDiscovery.parse("CARRO-UPDATE 1 http://192.168.1.20:8765/update.json"))
        assertNull(LanDiscovery.parse("HELLO"))
        assertNull("alleen thuisnetwerk", LanDiscovery.parse("CARRO-UPDATE 1 http://8.8.8.8:8765/update.json"))
    }

    @Test fun `http alleen binnen het eigen netwerk`() {
        assertTrue(UpdateUrls.allowed("https://github.com/x/update.json"))
        assertTrue(UpdateUrls.allowed("http://192.168.1.20:8765/update.json"))
        assertTrue(UpdateUrls.allowed("http://10.0.0.5:8765/a.apk"))
        assertTrue(UpdateUrls.allowed("http://172.20.1.2:8765/a.apk"))
        assertFalse(UpdateUrls.allowed("http://example.com/a.apk"))
        assertFalse(UpdateUrls.allowed("http://172.40.1.2/a.apk"))
        assertFalse(UpdateUrls.allowed("ftp://192.168.1.2/a.apk"))
    }

    @Test fun `manifest van de pc met relatieve apk`() {
        val m = UpdateManifest.parse(
            """{"versionCode":13,"versionName":"1.7.0","apk":"CarroLauncher-1.7.0-13.apk","sha256":"$sha"}""",
            "http://192.168.1.20:8765/update.json",
        )!!
        assertEquals("http://192.168.1.20:8765/CarroLauncher-1.7.0-13.apk", m.apkUrl)
    }

    @Test fun `apk van internet mag geen http zijn`() =
        assertNull(UpdateManifest.parse("""{"versionCode":13,"versionName":"1.7.0","apk":"http://example.com/a.apk","sha256":"$sha"}""", "https://github.com/x/update.json"))
}
