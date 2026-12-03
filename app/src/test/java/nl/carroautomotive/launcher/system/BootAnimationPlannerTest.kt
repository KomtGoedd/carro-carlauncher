package nl.carroautomotive.launcher.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BootAnimationPlannerTest {

    private val src = "/data/local/tmp/carro_bootanimation.zip"

    @Test
    fun `met Magisk wordt een systemless module geschreven op de actieve locatie`() {
        val plan = BootAnimationPlanner.plan(src, hasMagisk = true, existing = setOf("/system/media/bootanimation.zip"))
        assertEquals(BootAnimationPlanner.Method.MAGISK_MODULE, plan.method)
        assertEquals("/system/media/bootanimation.zip", plan.target)
        assertTrue(plan.commands.any { it.contains("/data/adb/modules/carro_bootanimation/system/media/bootanimation.zip") })
        assertTrue(plan.commands.any { it.contains("module.prop") })
    }

    @Test
    fun `product-locatie gaat voor systeem (zoals AOSP zoekt)`() {
        val plan = BootAnimationPlanner.plan(
            src, hasMagisk = true,
            existing = setOf("/system/media/bootanimation.zip", "/product/media/bootanimation.zip"),
        )
        assertEquals("/product/media/bootanimation.zip", plan.target)
        assertTrue(plan.commands.any { it.contains("/data/adb/modules/carro_bootanimation/system/product/media/bootanimation.zip") })
    }

    @Test
    fun `oem-partitie kan Magisk niet overlayen, dus direct vervangen met back-up`() {
        val plan = BootAnimationPlanner.plan(src, hasMagisk = true, existing = setOf("/oem/media/bootanimation.zip"))
        assertEquals(BootAnimationPlanner.Method.DIRECT, plan.method)
        assertTrue(plan.commands.first().startsWith("mkdir -p /sdcard/Carro/backup"))
        assertTrue(plan.commands.any { it == "[ -f /oem/media/bootanimation.zip ] && cp -n /oem/media/bootanimation.zip /sdcard/Carro/backup/oem_media_bootanimation.zip || true" })
        assertTrue(plan.commands.any { it.contains("rw,remount /oem") })
    }

    @Test
    fun `zonder Magisk direct vervangen op systeem, met back-up en juiste rechten`() {
        val plan = BootAnimationPlanner.plan(src, hasMagisk = false, existing = emptySet())
        assertEquals(BootAnimationPlanner.Method.DIRECT, plan.method)
        assertEquals("/system/media/bootanimation.zip", plan.target)
        assertTrue(plan.commands.contains("chmod 644 /system/media/bootanimation.zip"))
        assertTrue(plan.commands.any { it.contains("mount -o rw,remount /system") })
    }
}
