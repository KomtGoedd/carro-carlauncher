package nl.carroautomotive.launcher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RoundedTest {

    @Test fun `vierkante hoes in breed vlak vult de breedte en centreert verticaal`() {
        val f = CropFit.of(srcW = 300, srcH = 300, dstW = 600f, dstH = 400f)
        assertEquals(2f, f.scale, 0.0001f)
        assertEquals(0f, f.dx, 0.0001f)
        assertEquals(-100f, f.dy, 0.0001f) // 600 hoog geschaald, 100 boven en onder eraf
    }

    @Test fun `brede hoes in vierkant vlak vult de hoogte en centreert horizontaal`() {
        val f = CropFit.of(srcW = 400, srcH = 200, dstW = 100f, dstH = 100f)
        assertEquals(0.5f, f.scale, 0.0001f)
        assertEquals(-50f, f.dx, 0.0001f)
        assertEquals(0f, f.dy, 0.0001f)
    }

    @Test fun `lege bron geeft geen deling door nul`() {
        val f = CropFit.of(srcW = 0, srcH = 0, dstW = 100f, dstH = 100f)
        assertEquals(1f, f.scale, 0.0001f)
    }

    /**
     * Modifier.clip met een afgeronde vorm is op headunits met PowerVR (Skia, Android 9) extreem duur:
     * gemeten 125 ms per beeld tegen 15 ms zonder. Gebruik background(kleur, vorm), RoundedImage of
     * Modifier.roundedLayer (zie Rounded.kt).
     */
    @Test fun `geen clip in de schermen van carro`() {
        val src = File("src/main/java")
        assertTrue("bronmap niet gevonden: ${src.absolutePath}", src.isDirectory)
        val hits = src.walkTopDown().filter { it.extension == "kt" }.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, line ->
                if (Regex("""\.clip\(""").containsMatchIn(line) && !line.trimStart().startsWith("//")) "${f.name}:${i + 1}: ${line.trim()}" else null
            }
        }.toList()
        assertTrue("clip() gevonden (traag op headunit-GPU):\n" + hits.joinToString("\n"), hits.isEmpty())
    }
}
