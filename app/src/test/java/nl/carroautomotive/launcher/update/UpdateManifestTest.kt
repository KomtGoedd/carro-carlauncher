package nl.carroautomotive.launcher.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateManifestTest {
    private val sha = "a".repeat(64)
    private val base = "https://github.com/KomtGoedd/carro-carlauncher/releases/latest/download/update.json"

    @Test fun `manifest lezen`() {
        val m = UpdateManifest.parse(
            """{ "versionCode": 5, "versionName": "1.3.0", "apk": "https://example.com/c.apk", "sha256": "$sha", "notes": "Nieuw: \"updates\"\nen meer" }""",
            base,
        )!!
        assertEquals(5, m.versionCode)
        assertEquals("1.3.0", m.versionName)
        assertEquals("https://example.com/c.apk", m.apkUrl)
        assertEquals("Nieuw: \"updates\"\nen meer", m.notes)
    }

    @Test fun `relatieve apk-link naast het manifest`() {
        val m = UpdateManifest.parse("""{"versionCode":5,"versionName":"1.3.0","apk":"CarroLauncher.apk","sha256":"$sha"}""", base)!!
        assertEquals("https://github.com/KomtGoedd/carro-carlauncher/releases/latest/download/CarroLauncher.apk", m.apkUrl)
    }

    @Test fun `onveilig of kapot manifest wordt geweigerd`() {
        assertNull(UpdateManifest.parse("""{"versionCode":5,"versionName":"1.3.0","apk":"http://x.nl/a.apk","sha256":"$sha"}""", base))
        assertNull(UpdateManifest.parse("""{"versionCode":5,"versionName":"1.3.0","apk":"a.apk","sha256":"xyz"}""", base))
        assertNull(UpdateManifest.parse("""{"versionName":"1.3.0","apk":"a.apk","sha256":"$sha"}""", base))
        assertNull(UpdateManifest.parse("<html>404</html>", base))
    }

    @Test fun `alleen een hogere versie is een update`() {
        val m = UpdateManifest(5, "1.3.0", "https://x/a.apk", sha, "")
        assertTrue(m.isNewerThan(4))
        assertFalse(m.isNewerThan(5))
        assertFalse(m.isNewerThan(6))
    }
}
