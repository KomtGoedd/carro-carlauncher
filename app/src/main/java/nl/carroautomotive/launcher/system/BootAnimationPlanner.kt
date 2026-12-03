package nl.carroautomotive.launcher.system

/**
 * Bepaalt hoe de Carro-bootanimatie geïnstalleerd wordt. Puur/testbaar: levert alleen
 * shell-commando's op die [RootShell] daarna als root uitvoert.
 *
 * De bootanimatie speelt alleen bij een volledige herstart; terugkomen uit standby
 * (ACC aan) slaat hem over — precies het gewenste gedrag.
 */
object BootAnimationPlanner {

    enum class Method { MAGISK_MODULE, DIRECT }

    data class Plan(val method: Method, val target: String, val commands: List<String>)

    /** Zoekvolgorde zoals Android's bootanimation-proces hem hanteert. */
    val searchOrder = listOf(
        "/product/media/bootanimation.zip",
        "/oem/media/bootanimation.zip",
        "/system/product/media/bootanimation.zip",
        "/system/media/bootanimation.zip",
    )

    const val MODULE_ID = "carro_bootanimation"
    private const val MODULE_DIR = "/data/adb/modules/$MODULE_ID"
    const val BACKUP_DIR = "/sdcard/Carro/backup"

    fun plan(source: String, hasMagisk: Boolean, existing: Set<String>): Plan {
        val target = searchOrder.firstOrNull { it in existing } ?: "/system/media/bootanimation.zip"
        val magiskPath = magiskOverlayPath(target)
        return if (hasMagisk && magiskPath != null) {
            Plan(Method.MAGISK_MODULE, target, magiskCommands(source, magiskPath))
        } else {
            Plan(Method.DIRECT, target, directCommands(source, target))
        }
    }

    /** Magisk kan alleen /system (incl. /system/product) systemless vervangen. */
    private fun magiskOverlayPath(target: String): String? = when {
        target.startsWith("/system/") -> target
        target.startsWith("/product/") -> "/system$target"
        else -> null
    }

    private fun magiskCommands(source: String, overlay: String): List<String> {
        val dest = "$MODULE_DIR$overlay"
        val dir = dest.substringBeforeLast('/')
        return listOf(
            "mkdir -p $dir",
            "cp -f $source $dest",
            "chmod 644 $dest",
            "printf 'id=$MODULE_ID\\nname=Carro Automotive bootanimatie\\nversion=1.0\\nversionCode=1\\nauthor=Carro Automotive\\ndescription=Carro opstartanimatie (systemless)\\n' > $MODULE_DIR/module.prop",
            "chcon -R u:object_r:system_file:s0 $MODULE_DIR/system 2>/dev/null; true",
        )
    }

    private fun directCommands(source: String, target: String): List<String> {
        val partition = "/" + target.removePrefix("/").substringBefore('/')
        val backupName = target.removePrefix("/").substringBeforeLast('.').replace('/', '_') + ".zip"
        val remountRw = if (partition == "/system") "mount -o rw,remount /system || mount -o rw,remount /"
        else "mount -o rw,remount $partition"
        val remountRo = if (partition == "/system") "mount -o ro,remount /system 2>/dev/null || mount -o ro,remount / 2>/dev/null; true"
        else "mount -o ro,remount $partition 2>/dev/null; true"
        return listOf(
            "mkdir -p $BACKUP_DIR",
            "[ -f $target ] && cp -n $target $BACKUP_DIR/$backupName || true",
            remountRw,
            "mkdir -p ${target.substringBeforeLast('/')}",
            "cp -f $source $target",
            "chmod 644 $target",
            "chcon u:object_r:system_file:s0 $target 2>/dev/null; true",
            remountRo,
        )
    }

    /** Terugzetten: module weg, of back-up terugkopiëren. */
    fun restoreCommands(plan: Plan): List<String> = when (plan.method) {
        Method.MAGISK_MODULE -> listOf("rm -rf $MODULE_DIR")
        Method.DIRECT -> {
            val backupName = plan.target.removePrefix("/").substringBeforeLast('.').replace('/', '_') + ".zip"
            val partition = "/" + plan.target.removePrefix("/").substringBefore('/')
            listOf(
                if (partition == "/system") "mount -o rw,remount /system || mount -o rw,remount /" else "mount -o rw,remount $partition",
                "cp -f $BACKUP_DIR/$backupName ${plan.target}",
                "chmod 644 ${plan.target}",
            )
        }
    }
}
