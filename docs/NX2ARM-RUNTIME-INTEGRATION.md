# Nx2Arm runtime integration — ComT-Deluxe

## Source and license

- Repository: https://github.com/zFitness/nx2arm
- Pinned ref: `arm-quick`
- Commit: `ac679f3aa1a3d6b41d590e409c692a04e8734bf5`
- Submodule: `vendor/nx2arm`
- License: GPL-3.0-or-later for the phone app; retain upstream notices and third-party licenses.

The ComT Android module compiles Nx2Arm's Java/Kotlin sources, resources and assets into the same application ID (`com.lixmodz.comtdeluxe`). The manifest uses Nx2Arm's `NxApp` application class and foreground services while keeping ComT's portrait activity as the only launcher entry.

## Connected on-device flow

ComT's activity is a Hilt entry point and uses the actual Nx2Arm application graph:

1. `EnvironmentSetup` unpacks/validates the staged Linux rootfs, Python, ARM64 toolchain and .NET environment in app-private storage.
2. ComT resolves the selected local game folder and Prod.keys path. The app asks for Android all-files access because Nx2Arm's porter consumes real filesystem paths.
3. The selected Vulkan driver (`.zip` or `.so`) is installed through `DriverRepository`; the selected firmware ZIP is unpacked through `FirmwareRepository`.
4. ComT starts `PortService`. Nx2Arm runs `python -m porter.phone_cli port ... --app` on the phone. A small, reproducible patch adds a `vulkanDriver` intent extra and forwards `--vulkan-driver` through `PortRunner`; firmware forwarding already exists upstream.
5. ComT waits for the terminal `PortState`, requires `DONE`, and checks that the reported data-pack directory exists before saving it.
6. ComT launches Nx2Arm's `MainActivity` with `GameShortcuts.ACTION` and the Mario Kart 8 Deluxe title ID. Nx2Arm's own library/launch gate resolves the pack and starts its game activity. Later ComT launches use the saved pack path to request the same route directly.

The app does not use an unrelated external package or mark a folder URI as a prepared game. A successful APK build is not proof of successful game preparation or gameplay.

## Build payload

The payload is not a small Gradle dependency. The workflow downloads the public Nx2Arm rootfs release, builds/stages the toolchain and Python modules, builds `nx_extract` with the .NET SDK, builds the AdrenoTools Vulkan loader, finalizes the assets and compiles ComT with those assets.

The bridge script modifies only the checked-out submodule working tree in CI. The pinned upstream gitlink remains unchanged.

## Mario Kart 8 Deluxe compatibility

Title ID: `0100152000022000`.

The pinned Nx2Arm tree has `game.tsv` and shader/profile data but no `android.tsv`. The upstream checklist says a game without `android.tsv` is not yet ported to Android; the porter may attempt it with `--experimental`, but it may fail.

A separate candidate profile from shirai91/nx2android PR #146 (commit `b4f797d`) reports testing on a Galaxy S24 Ultra / Snapdragon 8 Gen 3 / Adreno 750. It is not in the pinned Nx2Arm tree and is not validated on the POCO F7 Ultra. ComT therefore keeps the game status experimental and does not claim confirmed compatibility.

## Current validation

- [x] Nx2Arm source pinned and compiled as part of the ComT app source set.
- [x] ComT calls the real `PortService` and observes `PortState`.
- [x] Prod.keys path is passed to the phone porter.
- [x] Firmware ZIP import is connected to `FirmwareRepository`.
- [x] Vulkan driver import is connected to `DriverRepository`; the bridge forwards `--vulkan-driver`.
- [x] Successful port state and an existing data-pack directory are required before direct launch is recorded.
- [ ] Full ComT APK build with the staged payload must pass in Actions.
- [ ] Mario Kart 8 Deluxe experimental port must complete successfully on the POCO F7 Ultra.
- [ ] The game must launch and be tested on the device.

Game dumps, keys, firmware, saves, shaders and generated data packs remain on the player's device and are never uploaded to CI.
