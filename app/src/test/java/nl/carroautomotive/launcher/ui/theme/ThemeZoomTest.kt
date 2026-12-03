package nl.carroautomotive.launcher.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeZoomTest {

    @Test fun `zoom maakt alles evenredig groter`() {
        assertEquals(0.8f, DesignScale.factor(1024, 600, zoom = 1f), 0.001f)
        assertEquals(1.0f, DesignScale.factor(1024, 600, zoom = 1.25f), 0.001f)
    }

    @Test fun `kleine schermen krijgen automatisch een grotere zoom`() {
        assertEquals(1.25f, Zoom.auto(1024, 600), 0.001f) // 7 inch Corsa D
        assertEquals(1.0f, Zoom.auto(1280, 720), 0.001f)
        assertEquals(1.0f, Zoom.auto(1920, 1080), 0.001f)
    }

    @Test fun `zoomstappen zijn vast en begrensd`() {
        assertEquals(listOf(1.0f, 1.12f, 1.25f, 1.4f), Zoom.steps.map { it.factor })
        assertEquals(1.4f, Zoom.clamp(3f), 0.001f)
        assertEquals(1.0f, Zoom.clamp(0.2f), 0.001f)
    }

    @Test fun `carro-rood is standaard, onbekend thema valt terug op carro`() {
        assertEquals("carro", Palettes.default.id)
        assertEquals("Carro", Palettes.default.name)
        assertEquals(0xFFE50000.toInt(), Palettes.default.accent)
        assertEquals(Palettes.default, Palettes.byId("bestaat-niet"))
        assertTrue(Palettes.all.size >= 5)
        assertEquals(Palettes.all.map { it.id }.toSet().size, Palettes.all.size)
    }
}
