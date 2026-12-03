package nl.carroautomotive.launcher.dev

import android.content.Intent

/** Eén automatische controle met (optioneel) een reparatie. */
interface Check {
    val id: String
    val title: String

    enum class Status { FAIL, ERROR, WARN, OK, SKIPPED }

    data class Diagnosis(val status: Status, val detail: String, val fixable: Boolean = false)

    sealed interface Fix {
        data class Fixed(val message: String) : Fix
        /** Android vereist een handeling van de gebruiker: open dit scherm. */
        data class NeedsUser(val message: String, val intent: Intent?) : Fix
        data class Failed(val message: String) : Fix
    }

    suspend fun diagnose(): Diagnosis
    suspend fun fix(): Fix = Fix.Failed("Niet automatisch op te lossen.")
}

data class CheckResult(val id: String, val title: String, val diagnosis: Check.Diagnosis)

/** Draait alle controles en reparaties. Puur: geen Android-afhankelijkheden, volledig getest. */
class Troubleshooter(private val checks: List<Check>) {

    data class FixReport(val fixed: Int, val needsUser: List<Check.Fix.NeedsUser>, val failed: Int, val results: List<CheckResult>)

    suspend fun runAll(): List<CheckResult> = checks.map { run(it) }

    suspend fun run(check: Check): CheckResult {
        val d = try {
            check.diagnose()
        } catch (e: Exception) {
            Check.Diagnosis(Check.Status.ERROR, "Controle mislukt: ${e.message}")
        }
        return CheckResult(check.id, check.title, d)
    }

    suspend fun fix(id: String): Pair<Check.Fix, CheckResult>? {
        val c = checks.firstOrNull { it.id == id } ?: return null
        val f = try { c.fix() } catch (e: Exception) { Check.Fix.Failed("Reparatie mislukt: ${e.message}") }
        return f to run(c)
    }

    /** Repareert alles wat kapot én repareerbaar is; schermen die de gebruiker moet openen worden teruggegeven. */
    suspend fun fixAll(): FixReport {
        var fixed = 0
        var failed = 0
        val needsUser = mutableListOf<Check.Fix.NeedsUser>()
        val results = checks.map { c ->
            val before = run(c)
            if (before.diagnosis.status == Check.Status.OK || !before.diagnosis.fixable) return@map before
            when (val f = try { c.fix() } catch (e: Exception) { Check.Fix.Failed(e.message.orEmpty()) }) {
                is Check.Fix.Fixed -> fixed++
                is Check.Fix.NeedsUser -> needsUser += f
                is Check.Fix.Failed -> failed++
            }
            run(c)
        }
        return FixReport(fixed, needsUser, failed, results)
    }
}

fun List<CheckResult>.sortedForDisplay(): List<CheckResult> = sortedBy { it.diagnosis.status.ordinal }
