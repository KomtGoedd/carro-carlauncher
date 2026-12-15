package nl.carroautomotive.launcher.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaLogic2Test {

    private val me = "nl.carroautomotive.launcher/nl.carroautomotive.launcher.media.CarroMediaListener"

    @Test fun `meldingstoegang toevoegen aan lege instelling`() {
        assertEquals(me, ListenerSetting.withComponent(null, me))
        assertEquals(me, ListenerSetting.withComponent("", me))
    }

    @Test fun `bestaande luisteraars blijven staan, geen dubbelen`() {
        assertEquals("a/b:$me", ListenerSetting.withComponent("a/b", me))
        assertEquals("a/b:$me", ListenerSetting.withComponent("a/b:$me", me))
        assertEquals("a/b:c/d:$me", ListenerSetting.withComponent("a/b::c/d:", me))
    }

    @Test fun `play sturen zodra bluetooth-muziek begint`() {
        assertTrue(BtFocusKick.shouldKick(wasPlaying = false, nowPlaying = true, lastKickAt = 0, now = 1_000))
    }

    @Test fun `geen play als hij al speelde of stopt`() {
        assertFalse(BtFocusKick.shouldKick(wasPlaying = true, nowPlaying = true, lastKickAt = 0, now = 1_000))
        assertFalse(BtFocusKick.shouldKick(wasPlaying = true, nowPlaying = false, lastKickAt = 0, now = 1_000))
    }

    @Test fun `niet vaker dan eens per 8 seconden`() {
        assertFalse(BtFocusKick.shouldKick(false, true, lastKickAt = 10_000, now = 15_000))
        assertTrue(BtFocusKick.shouldKick(false, true, lastKickAt = 10_000, now = 18_000))
    }
}
