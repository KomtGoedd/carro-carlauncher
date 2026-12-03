package nl.carroautomotive.launcher.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaLogicTest {

    @Test fun `bluetooth stuurt soms 'artiest - titel' als één titel`() {
        assertEquals("Snelle" to "Smoorverliefd", TrackText.split("Snelle - Smoorverliefd", ""))
        assertEquals("Snelle" to "Smoorverliefd", TrackText.split("Smoorverliefd", "Snelle"))
        assertEquals("" to "Intro", TrackText.split("Intro", ""))
    }

    @Test fun `bluetooth-bronnen herkennen`() {
        assertTrue(MediaSource.isBluetooth("com.android.bluetooth"))
        assertTrue(MediaSource.isBluetooth("com.ts.MainUI"))
        assertTrue(MediaSource.isBluetooth("com.syu.bt"))
        assertFalse(MediaSource.isBluetooth("com.spotify.music"))
    }

    @Test fun `hoes zoeken via itunes`() {
        val url = CoverSearch.url("Snelle", "Smoorverliefd")!!
        assertTrue(url.startsWith("https://itunes.apple.com/search?"))
        assertTrue(url.contains("term=Snelle+Smoorverliefd"))
        assertNull(CoverSearch.url("", ""))
    }

    @Test fun `hoes uit zoekresultaat in hoge resolutie`() {
        val json = """{"resultCount":1,"results":[{"wrapperType":"track","artworkUrl60":"https://is1.mzstatic.com/a/60x60bb.jpg","artworkUrl100":"https://is1-ssl.mzstatic.com/image/thumb/Music/x/100x100bb.jpg"}]}"""
        assertEquals("https://is1-ssl.mzstatic.com/image/thumb/Music/x/600x600bb.jpg", CoverSearch.parse(json))
        assertNull(CoverSearch.parse("""{"resultCount":0,"results":[]}"""))
    }

    @Test fun `automatisch hervatten bij starten van de auto`() {
        val now = 1_000_000L
        assertTrue(AutoResume.shouldResume(enabled = true, userPaused = false, isPlaying = false, lastAttemptAt = 0, now = now))
        assertFalse(AutoResume.shouldResume(enabled = false, userPaused = false, isPlaying = false, lastAttemptAt = 0, now = now))
        assertFalse("zelf op pauze gezet", AutoResume.shouldResume(true, userPaused = true, isPlaying = false, lastAttemptAt = 0, now = now))
        assertFalse("speelt al", AutoResume.shouldResume(true, false, isPlaying = true, lastAttemptAt = 0, now = now))
        assertFalse("net geprobeerd", AutoResume.shouldResume(true, false, false, lastAttemptAt = now - 30_000, now = now))
    }

    @Test fun `stil audiokanaal alleen open zolang bluetooth-muziek speelt`() {
        assertTrue(BtAudioKeepAlive.wanted(enabled = true, a2dpPlaying = true, btSessionPlaying = false))
        assertTrue(BtAudioKeepAlive.wanted(enabled = true, a2dpPlaying = false, btSessionPlaying = true))
        assertFalse(BtAudioKeepAlive.wanted(enabled = true, a2dpPlaying = false, btSessionPlaying = false))
        assertFalse(BtAudioKeepAlive.wanted(enabled = false, a2dpPlaying = true, btSessionPlaying = true))
    }

    @Test fun `phone link (zlink, cplink) herkennen als bron`() {
        assertTrue(MediaSource.isProjection("com.zjinnova.zlink"))
        assertTrue(MediaSource.isProjection("com.example.cplink"))
        assertFalse(MediaSource.isProjection("com.spotify.music"))
        assertFalse(MediaSource.isProjection("com.google.android.projection.gearhead"))
    }

    @Test fun `bronlabel voor het nu speelt-scherm`() {
        assertEquals("CarPlay", MediaSource.label(projection = true, bluetooth = false, phoneIsIphone = true, appLabel = "ZLink"))
        assertEquals("Android Auto", MediaSource.label(projection = true, bluetooth = false, phoneIsIphone = false, appLabel = "ZLink"))
        assertEquals("CarPlay / Android Auto", MediaSource.label(projection = true, bluetooth = false, phoneIsIphone = null, appLabel = "ZLink"))
        assertEquals("Bluetooth", MediaSource.label(projection = false, bluetooth = true, phoneIsIphone = null, appLabel = null))
        assertEquals("Spotify", MediaSource.label(projection = false, bluetooth = false, phoneIsIphone = null, appLabel = "Spotify"))
    }
}
