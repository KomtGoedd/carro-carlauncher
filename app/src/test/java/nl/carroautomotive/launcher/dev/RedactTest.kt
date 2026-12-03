package nl.carroautomotive.launcher.dev

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RedactTest {
    @Test fun `telefoonnummers en bluetooth-adressen worden weggelakt`() {
        val out = Redact.text("call to +31 6 1234 5678 / 0612345678 / 0031612345678 from AA:BB:CC:11:22:33")
        assertFalse(out.contains("1234"))
        assertFalse(out.contains("0612345678"))
        assertFalse(out.contains("AA:BB:CC"))
        assertTrue(out.contains("[nummer]"))
        assertTrue(out.contains("XX:XX:XX:XX:XX:XX"))
    }

    @Test fun `tijden, versies en builddatums blijven leesbaar`() {
        val line = "12-01 04:29:12.123  1234  1290 D HfpClient: v1.4.0 build 20230512 sdk 29"
        assertEquals(line, Redact.text(line))
    }
}

class PagesTest {
    @Test fun `lange tekst in pagina's, lange regels afgebroken`() {
        val text = (1..70).joinToString("\n") { "regel $it" } + "\n" + "x".repeat(250)
        val pages = Pages.split(text, linesPerPage = 30, maxChars = 100)
        assertEquals(3, pages.size)
        assertEquals("regel 1", pages[0].first())
        assertEquals(30, pages[0].size)
        assertTrue(pages.last().all { it.length <= 100 })
        assertEquals(70 + 3, pages.sumOf { it.size })
    }
}
