package nl.carroautomotive.launcher.dev

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinGuardTest {

    private class MemStore : PinGuard.Store {
        var data = mutableMapOf<String, String>()
        override fun get(key: String) = data[key]
        override fun put(key: String, value: String?) { if (value == null) data.remove(key) else data[key] = value }
    }

    private var now = 1_000_000L
    private fun guard(store: MemStore = MemStore(), default: String = "2580") = PinGuard(store, default) { now }

    @Test
    fun `standaard-pin werkt en wordt nooit leesbaar opgeslagen`() {
        val s = MemStore()
        val g = guard(s)
        assertEquals(PinGuard.Result.Ok, g.verify("2580"))
        assertTrue(g.isDefaultPin)
        assertFalse(s.data.values.any { it.contains("2580") })
    }

    @Test
    fun `verkeerde pin geeft resterende pogingen terug`() {
        val g = guard()
        val r = g.verify("1111")
        assertEquals(PinGuard.Result.Wrong(attemptsLeft = 4), r)
    }

    @Test
    fun `na vijf foute pogingen volgt lockout die oploopt`() {
        val g = guard()
        repeat(4) { g.verify("0000") }
        val r = g.verify("0000")
        assertEquals(PinGuard.Result.LockedOut(30_000L), r)
        assertEquals(PinGuard.Result.LockedOut(30_000L), g.verify("2580")) // ook goede pin geweigerd
        now += 30_001L
        repeat(4) { g.verify("0000") }
        assertEquals(PinGuard.Result.LockedOut(60_000L), g.verify("0000")) // verdubbelt
    }

    @Test
    fun `goede pin reset de teller`() {
        val g = guard()
        repeat(3) { g.verify("0000") }
        assertEquals(PinGuard.Result.Ok, g.verify("2580"))
        assertEquals(PinGuard.Result.Wrong(4), g.verify("0000"))
    }

    @Test
    fun `pin wijzigen vereist geldige nieuwe pin en overleeft herstart`() {
        val s = MemStore()
        val g = guard(s)
        assertFalse(g.change("2580", "12"))          // te kort
        assertFalse(g.change("9999", "4455"))        // oude pin fout
        assertTrue(g.change("2580", "445566"))
        val herstart = guard(s)
        assertEquals(PinGuard.Result.Ok, herstart.verify("445566"))
        assertNotEquals(PinGuard.Result.Ok, herstart.verify("2580"))
        assertFalse(herstart.isDefaultPin)
    }

    @Test
    fun `geldige pin is 4 tot 8 cijfers`() {
        assertTrue(PinGuard.isValidPin("1234"))
        assertTrue(PinGuard.isValidPin("12345678"))
        assertFalse(PinGuard.isValidPin("123"))
        assertFalse(PinGuard.isValidPin("12a4"))
        assertFalse(PinGuard.isValidPin("123456789"))
    }
}
