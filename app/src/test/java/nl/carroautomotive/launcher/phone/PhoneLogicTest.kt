package nl.carroautomotive.launcher.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneLogicTest {

    // ---------------------------------------------------------------- T9 / zoeken

    @Test fun `t9 matcht op begin van voor- of achternaam`() {
        assertTrue(T9.matches("Mohamed Karroumi", "664"))   // m-o-h
        assertTrue(T9.matches("Mohamed Karroumi", "527"))   // k-a-r
        assertFalse(T9.matches("Mohamed Karroumi", "999"))
    }

    @Test fun `zoeken op cijfers vindt ook het nummer, ongeacht opmaak`() {
        assertTrue(T9.matches("Garage", "0612", number = "+31 6 1234 5678"))
        assertTrue(T9.matches("Garage", "1234", number = "06-12345678"))
    }

    @Test fun `lege zoekterm matcht alles`() = assertTrue(T9.matches("Wie dan ook", ""))

    // ---------------------------------------------------------------- nummers

    @Test fun `nederlandse nummers netjes opmaken`() {
        assertEquals("06 12 34 56 78", PhoneNumbers.format("0612345678"))
        assertEquals("+31 6 12 34 56 78", PhoneNumbers.format("+31612345678"))
        assertEquals("020 123 4567", PhoneNumbers.format("0201234567"))
        assertEquals("112", PhoneNumbers.format("112"))
        assertEquals("+44 20 7946 0958", PhoneNumbers.format("+44 20 7946 0958")) // buitenland: laat staan
    }

    @Test fun `zelfde nummer herkennen ongeacht landcode`() {
        assertTrue(PhoneNumbers.same("+31 6 12345678", "0612345678"))
        assertTrue(PhoneNumbers.same("0031612345678", "06-123 456 78"))
        assertFalse(PhoneNumbers.same("0612345678", "0612345679"))
    }

    @Test fun `alleen geldige tekens kiesbaar`() {
        assertEquals("+31612345678", PhoneNumbers.dialable(" +31 (6) 1234-5678 "))
        assertEquals("*#06#", PhoneNumbers.dialable("*#06#"))
        assertNull(PhoneNumbers.dialable("hallo"))
    }

    // ---------------------------------------------------------------- route kiezen

    @Test fun `android-route als carro standaard telefoon-app is en er een bluetooth-telefoon is`() {
        assertEquals(CallRoute.ANDROID, CallRoute.choose(isDefaultDialer = true, btPhoneAccounts = 1, vendor = null))
    }

    @Test fun `junsun-route als android geen bluetooth-gesprekken doorgeeft`() {
        val v = VendorBt.Screens(pkg = "com.ts.MainUI", dial = "com.ts.bt.BtDialActivity")
        assertEquals(CallRoute.VENDOR, CallRoute.choose(isDefaultDialer = true, btPhoneAccounts = 0, vendor = v))
        assertEquals(CallRoute.VENDOR, CallRoute.choose(isDefaultDialer = false, btPhoneAccounts = 1, vendor = v))
    }

    @Test fun `geen route zonder beide`() =
        assertEquals(CallRoute.NONE, CallRoute.choose(isDefaultDialer = false, btPhoneAccounts = 0, vendor = null))

    // ---------------------------------------------------------------- junsun-schermen herkennen

    @Test fun `junsun MainUI-schermen worden herkend op activity-naam`() {
        val s = VendorBt.detect(
            "com.ts.MainUI",
            listOf(
                "com.ts.MainUI.MainActivity", "com.ts.bt.BtMusicActivity", "com.ts.bt.BTConnectActivity",
                "com.ts.bt.BtDialActivity", "com.ts.bt.BtContactsActivity", "com.ts.bt.BtCallLogActivity",
                "com.ts.main.navi.NaviMainActivity",
            ),
        )!!
        assertEquals("com.ts.bt.BtDialActivity", s.dial)
        assertEquals("com.ts.bt.BtContactsActivity", s.contacts)
        assertEquals("com.ts.bt.BtCallLogActivity", s.recents)
        assertEquals("com.ts.bt.BTConnectActivity", s.devices)
        assertEquals("com.ts.bt.BtMusicActivity", s.music)
    }

    @Test fun `app zonder bluetooth-schermen is geen vendor-app`() =
        assertNull(VendorBt.detect("com.ts.MainUI", listOf("com.ts.main.navi.NaviMainActivity", "com.ts.MainUI.MainActivity")))

    @Test fun `alleen een hoofdscherm telt als kiesscherm`() {
        val s = VendorBt.detect("com.syu.bt", listOf("com.syu.bt.BtAct", "com.syu.bt.act.ActBtAvState"))!!
        assertEquals("com.syu.bt.BtAct", s.dial)
        assertEquals("com.syu.bt.act.ActBtAvState", s.music)
    }

    // ---------------------------------------------------------------- recente oproepen

    @Test fun `opeenvolgende oproepen van hetzelfde nummer worden samengevoegd`() {
        val day = 86_400_000L
        val now = 10 * day + 12 * 3_600_000L
        val calls = listOf(
            CallEntry("0612345678", "Jan", CallEntry.Type.MISSED, now - 60_000, 0),
            CallEntry("+31612345678", "Jan", CallEntry.Type.MISSED, now - 120_000, 0),
            CallEntry("0201234567", null, CallEntry.Type.OUTGOING, now - day, 65),
            CallEntry("0612345678", "Jan", CallEntry.Type.INCOMING, now - 3 * day, 12),
        )
        val groups = RecentCalls.group(calls, now, java.util.TimeZone.getTimeZone("UTC"))
        assertEquals(3, groups.size)
        assertEquals(2, groups[0].count)
        assertEquals("Vandaag", groups[0].section)
        assertEquals("Gisteren", groups[1].section)
        assertEquals("Eerder", groups[2].section)
        assertEquals("020 123 4567", groups[1].title)
    }

    @Test fun `gespreksduur als mm-ss of u-mm-ss`() {
        assertEquals("0:07", CallClock.format(7))
        assertEquals("12:05", CallClock.format(725))
        assertEquals("1:02:03", CallClock.format(3723))
    }

    // ---------------------------------------------------------------- Bluetooth HFP direct (Junsun MT8163: geen Telecom)

    @Test fun `zonder telecom maar met bluetooth-belfunctie bellen we direct via hfp`() {
        assertEquals(CallRoute.HFP, CallRoute.choose(isDefaultDialer = false, btPhoneAccounts = 0, vendor = null, hfp = true))
        assertEquals(CallRoute.ANDROID, CallRoute.choose(isDefaultDialer = true, btPhoneAccounts = 1, vendor = null, hfp = true))
    }

    @Test fun `hfp-gespreksstatussen vertalen`() {
        assertEquals(CallUi.State.ACTIVE, HfpCallState.toUi(0))
        assertEquals(CallUi.State.HOLDING, HfpCallState.toUi(1))
        assertEquals(CallUi.State.DIALING, HfpCallState.toUi(2))
        assertEquals(CallUi.State.DIALING, HfpCallState.toUi(3))
        assertEquals(CallUi.State.RINGING, HfpCallState.toUi(4))
        assertEquals(CallUi.State.RINGING, HfpCallState.toUi(5))
        assertEquals(CallUi.State.ENDED, HfpCallState.toUi(7))
    }

    @Test fun `autochips-bluetooth-app van junsun wordt herkend`() {
        val s = VendorBt.detect("com.autochips.bluetooth", listOf("com.autochips.bluetooth.MainBluetoothActivity", "com.autochips.bluetooth.BtMusicActivity"))!!
        assertEquals("com.autochips.bluetooth.BtMusicActivity", s.music)
        assertEquals("com.autochips.bluetooth.MainBluetoothActivity", s.dial)
        assertTrue("com.autochips.bluetooth" in VendorBt.knownPackages)
    }

    @Test fun `onzinnummers van de telefoon tonen als onbekend`() {
        assertEquals("Onbekend nummer", CallUi(1, "4782418734235022929", null, CallUi.State.ACTIVE, 0, true).title)
        assertEquals("Onbekend nummer", CallUi(1, "", null, CallUi.State.RINGING, 0, true).title)
        assertEquals("06 12 34 56 78", CallUi(1, "0612345678", null, CallUi.State.RINGING, 0, true).title)
        assertEquals("Anouk", CallUi(1, "0612345678", "Anouk", CallUi.State.RINGING, 0, true).title)
        assertFalse(PhoneNumbers.plausible("4782418734235022929"))
        assertTrue(PhoneNumbers.plausible("+31612345678"))
    }
}
