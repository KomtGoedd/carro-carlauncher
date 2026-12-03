package nl.carroautomotive.launcher.system

import org.junit.Assert.assertEquals
import org.junit.Test

class BmpTest {
    @Test fun `24-bit bmp met juiste kop, opvulling en kleur`() {
        // 3x2 pixels: rij 0 rood/groen/blauw, rij 1 wit
        val px = intArrayOf(0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt(), -1, -1, -1)
        val b = Bmp.encode(px, 3, 2)
        val rowBytes = 12 // 3*3 = 9 → opgevuld tot 12
        assertEquals('B'.code.toByte(), b[0]); assertEquals('M'.code.toByte(), b[1])
        assertEquals(54 + rowBytes * 2, b.size)
        fun le32(o: Int) = (b[o].toInt() and 255) or ((b[o + 1].toInt() and 255) shl 8) or ((b[o + 2].toInt() and 255) shl 16) or ((b[o + 3].toInt() and 255) shl 24)
        assertEquals(b.size, le32(2)); assertEquals(54, le32(10)); assertEquals(3, le32(18)); assertEquals(2, le32(22))
        // onderste rij eerst (wit), daarna bovenste rij in BGR: rood = 00 00 FF
        assertEquals(-1, b[54].toInt())
        val top = 54 + rowBytes
        assertEquals(0, b[top].toInt()); assertEquals(0, b[top + 1].toInt()); assertEquals(-1, b[top + 2].toInt())
    }
}
