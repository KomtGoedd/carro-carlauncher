package nl.carroautomotive.launcher.ui.setup

import nl.carroautomotive.launcher.ui.settings.SystemState

/** Voortgang van de eerste-start assistent. Alle stappen zijn optioneel: je kunt altijd door. */
data class SetupProgress(val steps: List<Boolean>) {
    val done get() = steps.count { it }
    val total get() = steps.size
    val complete get() = done == total

    /** Bewust altijd true: een stap die op deze unit niet lukt (geen root, geblokkeerd menu) mag de installateur nooit vastzetten. */
    val canContinue get() = true

    val finishLabel get() = when {
        complete -> "Klaar — naar startscherm"
        done == 0 -> "Overslaan en doorgaan"
        else -> "Doorgaan"
    }

    val summary get() =
        if (complete) "Alle stappen afgerond"
        else "$done van $total stappen klaar · de rest kan later via Instellingen"

    companion object {
        fun of(s: SystemState) = SetupProgress(
            listOf(s.isDefaultHome, s.locationGranted, s.mediaAccess, s.disabledLaunchers.isNotEmpty(), s.bootAnimInstalled),
        )
    }
}
