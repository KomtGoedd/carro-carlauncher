package nl.carroautomotive.launcher.phone

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallScreenPolicyTest {

    @Test fun `carro is belafhandelaar via telecom`() {
        assertTrue(CallScreenPolicy.show(telecomBound = true, podofoMode = false, jancar = false))
    }

    @Test fun `jancar-unit zonder telecom krijgt vanzelf het carro-belscherm`() {
        assertTrue(CallScreenPolicy.show(telecomBound = false, podofoMode = false, jancar = true))
    }

    @Test fun `podofo-modus handmatig aan`() {
        assertTrue(CallScreenPolicy.show(telecomBound = false, podofoMode = true, jancar = false))
    }

    @Test fun `junsun zonder telecom laat de fabrieks-popup het doen`() {
        assertFalse(CallScreenPolicy.show(telecomBound = false, podofoMode = false, jancar = false))
    }

    @Test fun `jancar krijgt het belscherm als activity, nooit als zwevend venster`() {
        // Het zwevende Compose-venster liep op Jancar vast (eindeloos groeiende compositie → StackOverflow).
        assertFalse(CallScreenPolicy.useOverlay(jancar = true, overlayAllowed = true))
        assertTrue(CallScreenPolicy.useOverlay(jancar = false, overlayAllowed = true))
        assertFalse(CallScreenPolicy.useOverlay(jancar = false, overlayAllowed = false))
    }

    @Test fun `jancar-pakket herkennen`() {
        assertTrue(CallScreenPolicy.isJancar(listOf("com.android.settings", "com.jancar.btservice")))
        assertFalse(CallScreenPolicy.isJancar(listOf("com.hcn.bluetoothservice", "com.autochips.bluetooth")))
    }
}
