# Nx2Arm runtime integration — ComT-Deluxe

## Pinned source

ComT-Deluxe pins the upstream Nx2Arm repository as a Git submodule:

- Repository: https://github.com/zFitness/nx2arm
- Ref: `arm-quick`
- Commit: `ac679f3aa1a3d6b41d590e409c692a04e8734bf5`
- Local path: `vendor/nx2arm`
- License: GPL-3.0-or-later for the phone app; retain upstream notices and third-party licenses.

The submodule is a source dependency, not yet a linked Android library. The current ComT APK does not execute Nx2Arm code merely because the submodule is present.

## Why Nx2Arm is the on-device backend

The upstream Android app already has the mechanism this project needs:

1. It unpacks its Linux root filesystem, Python runtime, ARM64 toolchain and porter into app-private storage.
2. The Android foreground service runs `python -m porter.phone_cli port ... --app` on the phone.
3. The phone porter extracts the player's own game files, rewrites the title, translates shaders, builds the Android host and writes a data pack.
4. The app launches the game from that data pack; it does not build a separate game APK.

Relevant upstream files:

- `android/app/build.gradle.kts` — Android application and staged runtime assets.
- `android/app/src/main/java/com/nx/android/PortService.kt` — foreground port service.
- `android/app/src/main/java/com/nx/android/data/PortRunner.kt` — launches the phone porter.
- `porter/phone_port.py` and `porter/phone_cli.py` — on-device porting pipeline.
- `packaging/android-apk/build_apk.sh` and `build_assets.py` — build the APK and its large runtime payload.

The payload is not a small Gradle dependency. It includes a Linux rootfs, a compiler toolchain, Python modules, .NET components and native Vulkan/runtime pieces. A real integration must carry and initialize this payload, not merely copy Kotlin classes.

## Mario Kart 8 Deluxe profile status

Title ID: `0100152000022000`.

The pinned Nx2Arm tree has the game's `game.tsv` and shader/profile data, but **does not contain** `nxnative/dm/games/0100152000022000/android.tsv`. Upstream's `docs/PORT_CHECKLIST.md` says a game without `android.tsv` is not yet ported to Android; the porter can try it with `--experimental`, but it may fail.

A separate Android profile candidate was found in shirai91/nx2android PR #146 (commit `b4f797d`). That profile reports testing on a Galaxy S24 Ultra / Snapdragon 8 Gen 3, not on this POCO. It is not part of the pinned Nx2Arm source and must not be represented as an already validated Nx2Arm port.

## Integration sequence

1. Build the Nx2Arm phone app and payload from the pinned source, with all upstream licenses/notices.
2. Bring its on-device porter and runtime into the ComT app process/task; do not rely on an unrelated installed app or a fake package-launch shortcut.
3. Restrict the library and build flow to title ID `0100152000022000`, while retaining the portrait ComT home and landscape game activity.
4. Import a matching profile package locally and run the game's port through the on-device pipeline. Game dumps, keys, firmware, shader caches, saves and generated packs must stay on the user's device.
5. Only mark the game prepared after the upstream porter exits successfully and the expected data-pack manifest validates.
6. On later launches, validate the local pack and launch the game directly; if validation fails, return to preparation.

## Current state

- [x] Nx2Arm source pinned as `vendor/nx2arm`.
- [x] Candidate Android profile metadata is available in ComT assets.
- [x] The ComT Kotlin app can parse that metadata.
- [ ] Nx2Arm runtime/payload is not yet linked to ComT.
- [ ] Mario Kart 8 Deluxe has no Android profile in the pinned Nx2Arm branch.
- [ ] No on-device port has been run from ComT.
- [ ] No playable ComT APK has been produced or device-tested.

Do not call the app playable until the final two device-side steps pass on the target POCO.
