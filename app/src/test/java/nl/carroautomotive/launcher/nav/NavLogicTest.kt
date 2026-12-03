package nl.carroautomotive.launcher.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavLogicTest {

    @Test fun `google maps-melding lezen`() {
        val n = NavInfo.parse("com.google.android.apps.maps", "300 m", "Rechtsaf naar Stationsstraat", "14:32 aankomst · 12 min · 8,4 km", isNavigation = true)!!
        assertEquals("300 m", n.distance)
        assertEquals("Rechtsaf naar Stationsstraat", n.instruction)
        assertEquals("14:32 aankomst · 12 min · 8,4 km", n.eta)
        assertEquals(Maneuver.RIGHT, n.maneuver)
    }

    @Test fun `waze zet de afstand soms in de tekst`() {
        val n = NavInfo.parse("com.waze", "Linksaf naar A28", "Over 1,2 km", null, isNavigation = true)!!
        assertEquals("1,2 km", n.distance)
        assertEquals("Linksaf naar A28", n.instruction)
        assertEquals(Maneuver.LEFT, n.maneuver)
    }

    @Test fun `richting herkennen in nederlands en engels`() {
        assertEquals(Maneuver.ROUNDABOUT, Maneuver.from("Neem op de rotonde de 2e afslag"))
        assertEquals(Maneuver.RIGHT, Maneuver.from("Turn right onto Main St"))
        assertEquals(Maneuver.LEFT, Maneuver.from("Houd links aan"))
        assertEquals(Maneuver.STRAIGHT, Maneuver.from("Ga verder op A2"))
        assertEquals(Maneuver.ARRIVE, Maneuver.from("Je hebt je bestemming bereikt"))
    }

    @Test fun `gewone meldingen zijn geen navigatie`() =
        assertNull(NavInfo.parse("com.google.android.apps.maps", "Maps", "Locatie wordt gedeeld", null, isNavigation = false))
}
