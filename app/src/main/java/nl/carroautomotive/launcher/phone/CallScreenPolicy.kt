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

    fun isJancar(installed: Collection<String>): Boolean = JANCAR_BT_SERVICE in installed
}
