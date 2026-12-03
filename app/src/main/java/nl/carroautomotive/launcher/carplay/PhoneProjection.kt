package nl.carroautomotive.launcher.carplay

/**
 * Herkent telefoons aan de USB-poort en CarPlay/Android Auto-ontvanger-apps zoals ZLink en CPLink.
 * Puur en getest; de Android-kant staat in [CarPlayRepository].
 */
object PhoneProjection {

    enum class Phone { IPHONE, ANDROID }

    private const val APPLE = 0x05AC
    private const val GOOGLE = 0x18D1

    /** USB vendor-ID's van gangbare Android-telefoonmerken. */
    private val androidVendors = setOf(
        0x04E8, // Samsung
        0x2717, // Xiaomi
        0x2A70, // OnePlus
        0x12D1, // Huawei
        0x22B8, // Motorola
        0x0FCE, // Sony
        0x1004, // LG
        0x22D9, // OPPO / Realme
        0x2D95, // vivo
        0x0BB4, // HTC
        0x19D2, // ZTE
        0x0B05, // ASUS
        0x17EF, // Lenovo
    )

    @Suppress("UNUSED_PARAMETER")
    fun classifyUsb(vendorId: Int, productId: Int): Phone? = when {
        vendorId == APPLE -> Phone.IPHONE
        vendorId == GOOGLE -> Phone.ANDROID // Pixel en Android Open Accessory (0x2D00–0x2D05)
        vendorId in androidVendors -> Phone.ANDROID
        else -> null
    }

    /** Bekende pakketnamen eerst; daarna herkenning op trefwoord in pakketnaam of app-naam. */
    private val known = listOf("com.zjinnova.zlink")
    private val keywords = listOf("zlink", "cplink", "carplay", "autokit", "carlink", "phonelink")
    private val excluded = setOf("com.google.android.projection.gearhead") // Android Auto voor op de telefoon

    fun candidates(apps: List<Pair<String, String>>): List<String> {
        val matches = apps.filter { (pkg, label) ->
            pkg !in excluded && (pkg in known || keywords.any { k -> pkg.lowercase().contains(k) || label.lowercase().replace(" ", "").contains(k) })
        }.map { it.first }
        return matches.sortedBy { if (it in known) 0 else 1 }
    }
}
