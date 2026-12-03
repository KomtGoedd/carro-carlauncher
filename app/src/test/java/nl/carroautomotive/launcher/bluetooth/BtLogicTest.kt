package nl.carroautomotive.launcher.bluetooth

import org.junit.Assert.assertEquals
import org.junit.Test

class BtLogicTest {
    @Test fun `status per apparaat in gewone taal`() {
        assertEquals("Verbonden · bellen en muziek", BtDev.status(calls = true, audio = true, bonding = false))
        assertEquals("Verbonden · alleen bellen", BtDev.status(calls = true, audio = false, bonding = false))
        assertEquals("Verbonden · alleen muziek", BtDev.status(calls = false, audio = true, bonding = false))
        assertEquals("Niet verbonden", BtDev.status(calls = false, audio = false, bonding = false))
        assertEquals("Koppelen…", BtDev.status(calls = false, audio = false, bonding = true))
    }

    @Test fun `verbonden apparaten bovenaan, daarna op naam`() {
        val list = listOf(
            BtDev("1", "Zoë iPhone", BtDev.Kind.PHONE, bonded = true, calls = false, audio = false),
            BtDev("2", "Anna Galaxy", BtDev.Kind.PHONE, bonded = true, calls = false, audio = false),
            BtDev("3", "Mo iPhone", BtDev.Kind.PHONE, bonded = true, calls = true, audio = true),
        )
        assertEquals(listOf("3", "2", "1"), BtDev.sorted(list).map { it.address })
    }

    @Test fun `naamloze apparaten krijgen een leesbare naam`() =
        assertEquals("Onbekend apparaat", BtDev("4", null, BtDev.Kind.OTHER, false, false, false).displayName)
}
