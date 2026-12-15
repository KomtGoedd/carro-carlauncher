package nl.carroautomotive.launcher.phone

/**
 * Wanneer toont Carro zijn eigen belscherm?
 *
 * - Via Telecom: Carro is de echte belafhandelaar.
 * - Jancar/Podofo (com.jancar.btservice): geen Telecom, maar de fabrieks-belbalk is via adb te
 *   verbergen (appops SYSTEM_ALERT_WINDOW ignore op com.jancar.bluetooth); Carro neemt het dan over.
 *   Dit gaat vanzelf, zonder dat iemand eerst Podofo-modus hoeft aan te zetten.
 * - Junsun (com.hcn.*, com.autochips.bluetooth): de fabrieks-popup blijft, tenzij Podofo-modus aan staat.
 */
object CallScreenPolicy {
    const val JANCAR_BT_SERVICE = "com.jancar.btservice"

    fun show(telecomBound: Boolean, podofoMode: Boolean, jancar: Boolean): Boolean =
        telecomBound || podofoMode || jancar

    /**
     * Zwevend venster (overlay) of een gewoon scherm (PhoneActivity)? Op Jancar nooit het venster:
     * daar groeide de Compose-compositie van het overlay eindeloos tot een StackOverflow (2.0.0 én
     * 2.2.0, gezien op een Podofo). Als activity draait hetzelfde belscherm stabiel.
     */
    fun useOverlay(jancar: Boolean, overlayAllowed: Boolean): Boolean = overlayAllowed && !jancar

    fun isJancar(installed: Collection<String>): Boolean = JANCAR_BT_SERVICE in installed
}
