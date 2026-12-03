package nl.carroautomotive.launcher.apps

/**
 * Een gekozen app zoals Carro hem bewaart: pakket, en (sinds 1.3) het exacte scherm.
 * Nodig op Junsun: radio, bluetooth, camera, ... zijn allemaal schermen binnen com.ts.MainUI.
 * Opslagvorm: "pakket" of "pakket/volledige.Klasse".
 */
data class AppRef(val pkg: String, val cls: String? = null) {

    fun matches(packageName: String, className: String): Boolean =
        packageName == pkg && (cls == null || cls == className)

    override fun toString() = if (cls == null) pkg else "$pkg/$cls"

    companion object {
        private val name = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_$]+)*$")

        fun parse(raw: String?): AppRef? {
            val s = raw?.trim().orEmpty()
            if (s.isEmpty()) return null
            val pkg = s.substringBefore('/')
            val cls = if ('/' in s) s.substringAfter('/') else null
            if (!name.matches(pkg)) return null
            if (cls != null && (cls.isEmpty() || !name.matches(cls))) return null
            return AppRef(pkg, cls)
        }

        fun of(entry: AppEntry) = AppRef(entry.packageName, entry.component.className)
    }
}
