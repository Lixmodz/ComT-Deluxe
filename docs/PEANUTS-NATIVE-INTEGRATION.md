# WAA — Peanuts Native integration (Mario Kart 8 Deluxe)

## Scope

WAA remains a single-game Android app for Mario Kart 8 Deluxe (title ID `0100152000022000`). This migration must not add a game library or a game selector. Keep the WAA branding, portrait home screen, the existing in-game settings, the Vulkan driver choice, and the removal of the separate AI helper overlay.

The migration is developed on `feature/peanuts-native-mk8d`; do not merge it into `main` without the owner's permission.

## Pinned upstream source

- Repository: https://github.com/seph1709/peanuts-optimized
- Pinned commit: `1dcca1655e777e1a9b49eac05f1b83c46c879e5e`
- Submodule: `vendor/peanuts-native`
- Game profile: `dm/games/0100152000022000/game.tsv`
- WAA mirror: `app/src/main/assets/profiles/mario-kart-8-deluxe/peanuts-game.tsv`

The upstream Android implementation is not just a profile file. Its on-device build path includes the Android `.nup` reader/importer, the foreground `BuildService`, the on-device `Prepare`/`PackService` pipeline, the ARM64 native host built from `android/host`, and the JNI launcher. The packer rewrites game modules for Android and builds the shader data used by the host.

## Artifact validation gate

WAA now has an isolated `PeanutsNativeArtifactValidator` and JVM tests. The gate checks the upstream `pack.tsv` format, Android target, exact Mario Kart 8 Deluxe title ID, non-simulated status, every rewritten module and its completion key, the main build identity, a generated Vulkan shader library, and the ARM64 host, JNI launcher and importer libraries. A missing component blocks readiness instead of allowing the app to report a false successful preparation.

The validator is now called by WAA after the upstream build service reports success and again before a saved pack is opened on later app starts. It rejects incomplete, simulated, wrong-title or missing-native-component output. CI runs its JVM tests as part of the Android build.

**Terminology:** in Peanuts Native, `.nup` is a container format for the user's game dump (an input). Android preparation produces a pack directory with `pack.tsv`, rewritten modules, completion keys and shader data; it does not turn the prepared Android game into a single `.nup` output file.

**Input/output contract confirmed from the pinned Android implementation:** the upstream build pipeline accepts NSP/XCI/NSZ/XCZ and imports them into a `.nup`, or accepts an existing `.nup` / supported dump folder. WAA copies the selected folder tree into app-private storage, detects a single supported container inside it or treats the folder itself as a dump, copies the user's Prod.keys privately when an NSP/XCI import is needed, and calls the upstream BuildPipeline. The importer produces the `.nup`; on-device Prepare then produces the Android pack directory in the title-specific work area. The generated ARM64 `.so` files are host/launcher/importer/driver components, not a converted copy of the game's data.

## Important compatibility limit

The pinned upstream Mario Kart 8 Deluxe profile records Android progress beyond a CPU-only boot: on a Turnip device it reaches the title screen and menus at about 60 fps, but explicitly says an Android race remains unchecked. Full-race evidence in that profile is reported for iPhone/Mac, while Android local-wireless evidence is a separate feature report. Therefore the Android renderer has meaningful progress, but the profile does not establish that a complete race renders correctly on Android or that this WAA build works on the POCO F7 Ultra.

Therefore:
- Do not claim the game has been fully ported or that shader stutter is eliminated.
- Do not mark a package playable merely because a `.nup` exists.
- A completed preparation must be followed by native-host launch and device validation.
- Shader library generation/cache can reduce shader-compilation stalls, but cannot guarantee zero stutter.

## Migration stages

1. Pin and verify the upstream source and the exact Mario Kart 8 Deluxe profile. **Complete.**
2. Build the title-specific ARM64 host, launcher, importer and Vulkan loader libraries, and stage the on-device CPython packer. **Implemented in CI; the current run is checking the expanded APK integration.**
3. Add the WAA-only Android library adapter around the pinned upstream Java sources, resources, BuildService and PackService. **Implemented as the isolated `:peanuts-runtime` module, preserving WAA's own application namespace and Hilt Application.**
4. Connect WAA's single-game flow to BuildPipeline → Prepare/PackService, validate the real pack, and start Peanuts Native's GameActivity. **Wired in MainActivity. NSP/XCI import uses the selected Prod.keys; .nup and supported dump folders pass through. The saved build ID is reattached/resumed after an app restart.**
5. Use Peanuts Native's own driver, Keys and firmware managers from WAA; remove WAA's duplicate resource pickers and graphics-scaling controls. Keep only the 30/60 FPS cap selector (horizontal) and the existing resolution control. **The native resource screens are bridged through WAA and their picker results are returned to Peanuts Native.**
6. Build the APK in CI and test boot, graphics, sound, controls, save persistence, driver changes and repeat-launch on the target Android device. **Device validation is still pending.**

## Local-data boundary

Game dumps, `.nup` files, Prod.keys, firmware, saves, shader caches and generated packages must remain in app-private/device storage. CI may build public engine source and public profile metadata only; never upload the user's game files or keys as build artifacts.

## Current status

WAA now includes an isolated `:peanuts-runtime` Android library module that compiles the pinned upstream Java sources, including the on-device build and pack services, without replacing WAA's own Hilt Application or namespace. Its build packages the upstream CPython home and the exact MK8D packer tool inputs as `assets/pack/python.zip`, `tools.zip` and a content-derived version stamp. The APK also stages the title-specific host, JNI launcher, importer, Vulkan loader and hook libraries.

WAA's MainActivity now copies the selected game folder into app-private storage, passes a supported `.nup` or dump folder to BuildPipeline (or imports one NSP/XCI container using Keys installed through Peanuts Native), resumes/reattaches an interrupted build, validates the generated pack and launches the upstream GameActivity. WAA opens Peanuts Native's own driver, Keys and firmware screens. Its home settings retain resolution and expose only horizontal 30/60 FPS choices; the WAA graphics-scaling section is removed. Build progress and elapsed time are displayed from the upstream BuildListener callbacks.

**This is source-level integration, not proof of a working game yet.** The expanded APK must first pass CI, then the app must be installed and tested on the target Android device. The pinned MK8D profile reports Android title/menu progress but does not establish a complete Android race. Do not claim the game is fully playable, that performance is stable, or that shader stutter is eliminated until a real race is validated on-device.
