package nl.carroautomotive.launcher.sound

/**
 * De Carro-beltoon als systeembeltoon. Op Jancar/Podofo speelt de Bluetooth-stack zelf de
 * systeembeltoon bij een inkomend gesprek; door die te vervangen hoor je nooit twee tonen tegelijk.
 * We bewaren de vorige beltoon, zodat 'uit' hem netjes terugzet.
 */
object RingtonePlan {
    sealed interface Action {
        data object None : Action
        /** Onze beltoon zetten; [save] is de huidige, om later terug te zetten. */
        data class Set(val save: String?) : Action
        data class Restore(val value: String?) : Action
    }

    /** [saved] "" betekent: er was geen beltoon (ook dat zetten we terug). */
    fun decide(enabled: Boolean, current: String?, authority: String, saved: String?): Action {
        val mine = isOurs(current, authority)
        return when {
            enabled && !mine -> Action.Set(save = current)
            !enabled && mine && saved != null -> Action.Restore(saved)
            else -> Action.None
        }
    }

    /** 'content://<auth>/…' of, zoals Android 9 hem opslaat, 'content://0@<auth>/…'. */
    fun isOurs(uri: String?, authority: String): Boolean {
        val rest = uri?.removePrefix("content://") ?: return false
        if (rest == uri) return false
        return rest.substringAfter('@').startsWith("$authority/")
    }
}
