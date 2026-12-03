# Carro Launcher — richtlijnen

- Taal van UI-teksten en documentatie: Nederlands.
- Huisstijl staat in `ui/theme/Theme.kt` (afgeleid van carroautomotive.nl). Gebruik altijd `CarroColors`/`Carro.type`, nooit losse kleuren.
- Elke tikbare UI gebruikt `Modifier.pressable` (geluid + haptiek + veer-animatie).
- Root-/shell-logica: eerst een pure planner met unit-test (`TakeoverPlanner`, `BootAnimationPlanner`), daarna pas uitvoeren via `RootShell`. Pakketnamen altijd valideren vóór ze in een shell-commando komen.
- Nooit `com.android.settings` (FallbackHome) of setup-wizards uitschakelen; launchers met autodiensten alleen met expliciete `force`.
- UI-wijziging? Draai `./gradlew :app:recordPaparazziDebug` en commit de nieuwe screenshots.
- Assets (logo, iconen, geluiden, bootanimatie) komen uit `tools/generate_assets.py`; pas die aan in plaats van de binaire bestanden.
