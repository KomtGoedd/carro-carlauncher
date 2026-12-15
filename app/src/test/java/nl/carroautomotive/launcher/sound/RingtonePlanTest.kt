package nl.carroautomotive.launcher.sound

import org.junit.Assert.assertEquals
import org.junit.Test

class RingtonePlanTest {
    private val auth = "nl.carroautomotive.launcher.ringtone"
    private val ours = "content://$auth/carro_ring"
    private val factory = "content://media/internal/audio/media/189"

    @Test fun `aan en nog niet gezet - zetten en de oude bewaren`() {
        assertEquals(RingtonePlan.Action.Set(save = factory), RingtonePlan.decide(true, factory, auth, saved = null))
    }

    @Test fun `aan en al gezet - niets doen`() {
        assertEquals(RingtonePlan.Action.None, RingtonePlan.decide(true, ours, auth, saved = factory))
    }

    @Test fun `bewaarde beltoon niet overschrijven met de onze`() {
        // Bijv. na wissen van app-data terwijl Carro's beltoon nog actief is: niets kwijtraken.
        assertEquals(RingtonePlan.Action.None, RingtonePlan.decide(true, ours, auth, saved = null))
    }

    @Test fun `uit - oude beltoon terugzetten`() {
        assertEquals(RingtonePlan.Action.Restore(factory), RingtonePlan.decide(false, ours, auth, saved = factory))
    }

    @Test fun `uit en de gebruiker koos zelf al iets anders - afblijven`() {
        assertEquals(RingtonePlan.Action.None, RingtonePlan.decide(false, "content://media/internal/audio/media/7", auth, saved = factory))
    }

    @Test fun `android 9 zet er een gebruikersnummer in - nog steeds de onze`() {
        assertEquals(RingtonePlan.Action.None, RingtonePlan.decide(true, "content://0@$auth/carro_ring", auth, saved = factory))
        assertEquals(RingtonePlan.Action.Restore(factory), RingtonePlan.decide(false, "content://0@$auth/carro_ring", auth, saved = factory))
    }

    @Test fun `aan maar de gebruiker had geen beltoon - toch zetten`() {
        assertEquals(RingtonePlan.Action.Set(save = null), RingtonePlan.decide(true, null, auth, saved = null))
    }
}
