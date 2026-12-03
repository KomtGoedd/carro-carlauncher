package nl.carroautomotive.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetLayoutTest {
    @Test fun `standaard indeling`() =
        assertEquals(listOf(HomeWidget.CLOCK, HomeWidget.NAVIGATION, HomeWidget.MEDIA), WidgetLayout.parse(null))

    @Test fun `opslaan en teruglezen`() {
        val l = listOf(HomeWidget.SPEEDOMETER, HomeWidget.MEDIA, HomeWidget.QUICK)
        assertEquals(l, WidgetLayout.parse(WidgetLayout.format(l)))
    }

    @Test fun `onbekende of ontbrekende plekken vallen terug op standaard`() =
        assertEquals(listOf(HomeWidget.FAVORITES, HomeWidget.NAVIGATION, HomeWidget.MEDIA), WidgetLayout.parse("favorites,raar"))

    @Test fun `één plek wijzigen`() =
        assertEquals(
            listOf(HomeWidget.CLOCK, HomeWidget.QUICK, HomeWidget.MEDIA),
            WidgetLayout.replace(WidgetLayout.defaults, 1, HomeWidget.QUICK),
        )

    @Test fun `volume en helderheid in stappen, begrensd`() {
        assertEquals(6, QuickMath.step(5, max = 15, up = true))
        assertEquals(15, QuickMath.step(15, max = 15, up = true))
        assertEquals(0, QuickMath.step(0, max = 15, up = false))
        assertEquals(153, QuickMath.brightness(128, up = true)) // +10% van 255
        assertEquals(10, QuickMath.brightness(20, up = false)) // nooit helemaal zwart
    }
}
