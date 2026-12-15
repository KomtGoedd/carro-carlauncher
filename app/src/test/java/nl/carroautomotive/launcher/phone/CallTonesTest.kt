package nl.carroautomotive.launcher.phone

import nl.carroautomotive.launcher.phone.CallUi.State.ACTIVE
import nl.carroautomotive.launcher.phone.CallUi.State.DIALING
import nl.carroautomotive.launcher.phone.CallUi.State.ENDED
import nl.carroautomotive.launcher.phone.CallUi.State.HOLDING
import nl.carroautomotive.launcher.phone.CallUi.State.RINGING
import org.junit.Assert.assertEquals
import org.junit.Test

class CallTonesTest {

    @Test fun `opnemen van inkomend gesprek geeft verbind-geluid`() {
        assertEquals(CallTones.Tone.CONNECTED, CallTones.next(mapOf(1 to RINGING), mapOf(1 to ACTIVE)))
    }

    @Test fun `uitgaand gesprek wordt opgenomen`() {
        assertEquals(CallTones.Tone.CONNECTED, CallTones.next(mapOf(1 to DIALING), mapOf(1 to ACTIVE)))
    }

    @Test fun `ophangen na een gesprek geeft ophang-geluid`() {
        assertEquals(CallTones.Tone.ENDED, CallTones.next(mapOf(1 to ACTIVE), emptyMap()))
        assertEquals(CallTones.Tone.ENDED, CallTones.next(mapOf(1 to ACTIVE), mapOf(1 to ENDED)))
        assertEquals(CallTones.Tone.ENDED, CallTones.next(mapOf(1 to DIALING), emptyMap()))
    }

    @Test fun `gemist of geweigerd gesprek is stil`() {
        assertEquals(null, CallTones.next(mapOf(1 to RINGING), emptyMap()))
    }

    @Test fun `wacht en hervatten geven geen geluid`() {
        assertEquals(null, CallTones.next(mapOf(1 to ACTIVE), mapOf(1 to HOLDING)))
        assertEquals(null, CallTones.next(mapOf(1 to HOLDING), mapOf(1 to ACTIVE)))
    }

    @Test fun `tweede gesprek ophangen terwijl het eerste doorloopt is stil`() {
        assertEquals(null, CallTones.next(mapOf(1 to ACTIVE, 2 to ACTIVE), mapOf(1 to ACTIVE)))
    }

    @Test fun `zelfde status opnieuw is stil`() {
        assertEquals(null, CallTones.next(mapOf(1 to ACTIVE), mapOf(1 to ACTIVE)))
    }
}
