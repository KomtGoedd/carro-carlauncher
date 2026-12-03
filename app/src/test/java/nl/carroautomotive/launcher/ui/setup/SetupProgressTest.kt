package nl.carroautomotive.launcher.ui.setup

import nl.carroautomotive.launcher.ui.settings.SystemState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupProgressTest {

    @Test fun `niets gedaan - je kunt toch door`() {
        val p = SetupProgress.of(SystemState())
        assertEquals(0, p.done)
        assertEquals(5, p.total)
        assertFalse(p.complete)
        assertTrue(p.canContinue)
        assertEquals("Overslaan en doorgaan", p.finishLabel)
    }

    @Test fun `deels gedaan - doorgaan met resterende stappen benoemd`() {
        val p = SetupProgress.of(SystemState(isDefaultHome = true, locationGranted = true))
        assertEquals(2, p.done)
        assertTrue(p.canContinue)
        assertEquals("Doorgaan", p.finishLabel)
        assertEquals("2 van 5 stappen klaar · de rest kan later via Instellingen", p.summary)
    }

    @Test fun `alles gedaan`() {
        val p = SetupProgress.of(
            SystemState(isDefaultHome = true, locationGranted = true, mediaAccess = true,
                disabledLaunchers = listOf("Oud"), bootAnimInstalled = true),
        )
        assertTrue(p.complete)
        assertEquals("Klaar — naar startscherm", p.finishLabel)
        assertEquals("Alle stappen afgerond", p.summary)
    }

    @Test fun `ook tijdens een lopende actie kun je door`() {
        assertTrue(SetupProgress.of(SystemState(busy = "Root controleren…")).canContinue)
    }
}
