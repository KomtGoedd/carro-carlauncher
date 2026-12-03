package nl.carroautomotive.launcher.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class DesignScaleTest {
    @Test fun `ontwerp 1280x720 op elk scherm passend`() {
        assertEquals(1f, DesignScale.factor(1280, 720), 0.001f)
        assertEquals(1.5f, DesignScale.factor(1920, 1080), 0.001f)
        assertEquals(0.8f, DesignScale.factor(1024, 600), 0.001f)
    }

    @Test fun `met zichtbare statusbalk bepaalt de hoogte`() =
        assertEquals(672f / 720f, DesignScale.factor(1280, 672), 0.001f)

    @Test fun `staand scherm of onzin valt terug op veilige waarde`() {
        assertEquals(0.5f, DesignScale.factor(640, 1200), 0.001f)
        assertEquals(1f, DesignScale.factor(0, 0), 0.001f)
    }
}
