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

The upstream Android implementation is not just a profile file. Its on-device build path includes the Android `.nup` reader/importer, the foreground `BuildService`, the on-device `Prepare`/ `PackService` pipeline, the ARM64 native host built from `android/host`, and the JNI launcher. The packer rewrites game modules for Android and builds the shader data used by the host.

## Artifact validation gate

WAA now has an isolated `PeanutsNativeArtifactValidator` and JVM tests. The gate checks the upstream `pack.tsv` format, Android target, exact Mario Kart 8 Deluxe title ID, non-simulated status, every rewritten module and its completion key, the main build identity, a generated Vulkan shader library, and the ARM64 host, JNI launcher and importer libraries. A missing component blocks readiness instead of allowing the app to report a false successful preparation.

This is a validation component only. It is not yet connected to the current Nx2Arm startup flow and does not itself import files, run Prepare, or launch the native host. CI now runs its unit tests after the Android debug APK build.

**Terminology:** in Peanuts Native, `.nup` is a container format for the user's game dump (an input). Android preparation produces a pack directory with `pack.tsv`, rewritten modules, completion keys and shader data; it does not turn the prepared Android game into a single `.nup` output file.

## Important compatibility limit

The upstream Android README currently describes the host as booting the game's CPU side and replaying NVN clears, copies and presents on Vulkan; it explicitly says Vulkan draw calls are not implemented yet. The Mario Kart 8 Deluxe profile's demonstrated full-race claim is for iPhone/Mac, while the profile separately records a full local wireless race between Android devices. Neither statement proves that the Android Vulkan renderer is complete or that this WAA build will render the whole game correctly on the POCO F7 Ultra.

Therefore:
- Do not claim the game has been fully ported or that shader stutter is eliminated.
- Do not mark a package playable merely because a `.nup` exists.
- A completed preparation must be followed by native-host launch and device validation.
- Shader library generation/cache can reduce shader-compilation stalls, but cannot guarantee zero stutter.

## Migration stages

1. Pin and verify the upstream source and the exact Mario Kart 8 Deluxe profile. **Complete.**
2. Build the title-specific ARM64 host, JNI launcher and importer from the pinned upstream CMake project, then stage those three libraries into the WAA APK. **The title-specific native libraries are built and staged into the APK workflow. CI now also builds and verifies the full AArch64 on-device Python packer stage (CPython 3.14, `libnxpack`, shader translator, SPIR-V tools, and supporting libraries) as a separate artifact. The Java bridge, foreground services, Android resources and packaging of the Python/tools ZIPs into the APK are still pending.**
3. Add a WAA-only adapter that imports the user's own game files locally, resumes the upstream build job, validates the generated pack and native host, and launches the one configured title. **The strict artifact validator is implemented; service/import/launch wiring remains.**
4. Change WAA's first-run flow so selecting the game and required local resources starts preparation automatically; when preparation and validation succeed, launch the game automatically.
5. On later app opens, validate the saved pack/runtime and launch directly. If invalid or interrupted, show repair/resume instead of a fake Play success.
6. Build the APK in CI and test boot, graphics, sound, controls, save persistence, driver changes and repeat-launch on the target Android device.

## Local-data boundary

Game dumps, `.nup` files, Prod.keys, firmware, saves, shader caches and generated packages must remain in app-private/device storage. CI may build public engine source and public profile metadata only; never upload the user's game files or keys as build artifacts.

## Current status

This branch pins the Peanuts Native source and mirrors the upstream Mario Kart 8 Deluxe profile. CI now compiles the title-specific `libnxhost_0100152000022000.so`, `libnxlaunch_0100152000022000.so` and `libnximport.so`, and downloads them into the WAA APK's `jniLibs/arm64-v8a` before packaging. This is native-library and packer-build integration, not a working launcher: WAA's current `MainActivity` still calls Nx2Arm `PortService`. The on-device packer stage is currently a separate CI artifact and is not yet packaged into the APK. The upstream Java `Native` bridge, `PackService`, build services, Android manifest declarations and pack-to-host launch flow are not wired yet. The current APK therefore still uses Nx2Arm for its existing preparation/startup flow. Do not claim Peanuts Native is playable until the bridge and preparation service are integrated and the Android renderer is validated.
