package nl.carroautomotive.launcher.dev

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TroubleshooterTest {

    private class FakeCheck(
        override val id: String,
        var status: Check.Status,
        private val fixable: Boolean = true,
        private val fixWorks: Boolean = true,
        private val throwOnDiagnose: Boolean = false,
    ) : Check {
        override val title = id
        var fixCalls = 0
        override suspend fun diagnose(): Check.Diagnosis {
            if (throwOnDiagnose) error("kapot")
            return Check.Diagnosis(status, "detail-$id", fixable && status != Check.Status.OK)
        }
        override suspend fun fix(): Check.Fix {
            fixCalls++
            if (fixWorks) status = Check.Status.OK
            return if (fixWorks) Check.Fix.Fixed("ok") else Check.Fix.Failed("nee")
        }
    }

    @Test
    fun `alle checks draaien, fouten worden ERROR in plaats van crash`() = runTest {
        val engine = Troubleshooter(listOf(FakeCheck("a", Check.Status.OK), FakeCheck("b", Check.Status.OK, throwOnDiagnose = true)))
        val r = engine.runAll()
        assertEquals(listOf(Check.Status.OK, Check.Status.ERROR), r.map { it.diagnosis.status })
        assertEquals("Controle mislukt: kapot", r[1].diagnosis.detail)
    }

    @Test
    fun `problemen staan bovenaan, ernstigste eerst`() = runTest {
        val engine = Troubleshooter(
            listOf(FakeCheck("ok", Check.Status.OK), FakeCheck("warn", Check.Status.WARN), FakeCheck("fail", Check.Status.FAIL)),
        )
        assertEquals(listOf("fail", "warn", "ok"), engine.runAll().sortedForDisplay().map { it.id })
    }

    @Test
    fun `alles oplossen repareert alleen wat kapot en repareerbaar is, en controleert daarna opnieuw`() = runTest {
        val ok = FakeCheck("ok", Check.Status.OK)
        val broken = FakeCheck("broken", Check.Status.FAIL)
        val info = FakeCheck("info", Check.Status.WARN, fixable = false)
        val stubborn = FakeCheck("stubborn", Check.Status.FAIL, fixWorks = false)
        val engine = Troubleshooter(listOf(ok, broken, info, stubborn))

        val report = engine.fixAll()

        assertEquals(0, ok.fixCalls)
        assertEquals(1, broken.fixCalls)
        assertEquals(0, info.fixCalls)
        assertEquals(1, stubborn.fixCalls)
        assertEquals(1, report.fixed)
        assertEquals(1, report.failed)
        assertEquals(Check.Status.OK, report.results.first { it.id == "broken" }.diagnosis.status)
        assertEquals(Check.Status.FAIL, report.results.first { it.id == "stubborn" }.diagnosis.status)
    }
}
