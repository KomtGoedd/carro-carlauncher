package nl.carroautomotive.launcher.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TakeoverPlannerTest {

    private val self = "nl.carroautomotive.launcher"

    private fun home(
        pkg: String,
        activity: String = "$pkg.Launcher",
        bootReceiver: Boolean = false,
        persistent: Boolean = false,
        systemUid: Boolean = false,
    ) = HomeCandidate(pkg, activity, hasBootReceiver = bootReceiver, isPersistent = persistent, usesSystemUid = systemUid)

    @Test
    fun `oude launcher wordt uitgeschakeld, Carro zelf nooit`() {
        val plan = TakeoverPlanner.plan(self, listOf(home(self), home("com.android.launcher3")), sdkInt = 30)
        assertEquals(listOf("com.android.launcher3"), plan.toDisable)
        assertTrue(plan.kept.isEmpty())
    }

    @Test
    fun `systeem-vangnet FallbackHome en setup-wizards worden nooit aangeraakt`() {
        val plan = TakeoverPlanner.plan(
            self,
            listOf(
                home("com.android.settings", "com.android.settings.FallbackHome"),
                home("com.google.android.setupwizard"),
                home("com.android.provision"),
            ),
            sdkInt = 30,
        )
        assertTrue(plan.toDisable.isEmpty())
        assertTrue(plan.kept.isEmpty()) // stil overgeslagen: geen echte launchers
    }

    @Test
    fun `launcher die ook autodiensten draait blijft aan, maar Carro wordt wel standaard`() {
        val plan = TakeoverPlanner.plan(
            self,
            listOf(home("com.junsun.carlauncher", bootReceiver = true), home("com.syu.launcher", systemUid = true), home("com.x.l", persistent = true)),
            sdkInt = 30,
        )
        assertTrue(plan.toDisable.isEmpty())
        assertEquals(
            listOf("com.junsun.carlauncher", "com.syu.launcher", "com.x.l"),
            plan.kept.map { it.packageName },
        )
    }

    @Test
    fun `geforceerd uitschakelen negeert de dienst-check maar nooit het vangnet`() {
        val plan = TakeoverPlanner.plan(
            self,
            listOf(home("com.junsun.carlauncher", bootReceiver = true), home("com.android.settings", "com.android.settings.FallbackHome")),
            sdkInt = 30,
            force = true,
        )
        assertEquals(listOf("com.junsun.carlauncher"), plan.toDisable)
    }

    @Test
    fun `commando's gebruiken home-rol op Android 10+ en set-home-activity daarvoor`() {
        val q = TakeoverPlanner.plan(self, listOf(home("com.android.launcher3")), sdkInt = 29)
        assertEquals(
            listOf(
                "cmd role add-role-holder --user 0 android.app.role.HOME $self",
                "pm disable-user --user 0 com.android.launcher3",
            ),
            q.commands("$self/.MainActivity"),
        )
        val n = TakeoverPlanner.plan(self, listOf(home("com.android.launcher3")), sdkInt = 27)
        assertEquals("cmd package set-home-activity $self/.MainActivity", n.commands("$self/.MainActivity").first())
    }

    @Test
    fun `herstel schakelt precies de eerder uitgeschakelde pakketten weer in`() {
        assertEquals(
            listOf("pm enable com.a", "pm enable com.b"),
            TakeoverPlanner.restoreCommands(listOf("com.a", "com.b")),
        )
    }

    @Test
    fun `pakketnamen met shell-tekens worden geweigerd`() {
        val plan = TakeoverPlanner.plan(self, listOf(home("com.evil; reboot")), sdkInt = 30)
        assertTrue(plan.toDisable.isEmpty())
    }
}
