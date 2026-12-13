# ComT-Deluxe: source setup and build status

## 1. Get the source

Clone the project with its pinned nx2Arm submodule:

```bash
git clone --branch comt-single-game-ui --recurse-submodules https://github.com/Lixmodz/ComT-Deluxe.git
cd ComT-Deluxe
```

The source is pinned to nx2Arm `v0.4.1-alpha04` at commit `bc662db87ce50b71b6ba3347a7d7e277a032fc60`.

## 2. What the upstream Android app already does

The nx2Arm phone app provides the important underlying workflow:

- guided first-run setup and its own on-device environment;
- choose the user's own game file, including matching updates/DLC alongside it;
- port the game on the phone with progress reporting;
- keep completed ports in a library;
- manage/import Vulkan drivers and choose a driver for a game;
- run a port and, on supported versions, export it as a standalone game APK.

The exported game APK is not the same thing as the ComT-Deluxe launcher. The ComT patch in `scripts/apply-comt-patch.py` applies the single-game identity to the Android source: the library shows only Title ID `0100152000022000`, the Builds screen rejects a different inspected Title ID, the multi-game profile-list shortcut is removed, and the app label/package ID are ComT-specific.

## 3. Build the Android application from source

The upstream project documents its developer setup in:

- `vendor/nx2arm/docs/GETTING_STARTED.md`
- `vendor/nx2arm/docs/DEVELOPMENT_GUIDE.md`
- `vendor/nx2arm/packaging/android-apk/`

First apply the ComT customization with `python3 scripts/apply-comt-patch.py` from the repository root. Then follow the upstream documented Android build command and dependencies for the pinned revision. The project carries a substantial Android runtime and toolchain; the Android app's normal player flow is not the same as building a modified launcher from source. The patch is currently validated for source application in CI; a full payload-bearing APK build and on-device test have not yet been completed.

No game files or keys are needed to compile the launcher source itself.

## 4. Mario Kart 8 Deluxe profile status

The pinned profile is `vendor/nx2arm/nxnative/dm/games/0100152000022000`. It identifies Mario Kart 8 Deluxe version 4.0.0.

At the pinned revision, the profile contains `game.tsv` and shader metadata but no `android.tsv`. The upstream `docs/PORT_CHECKLIST.md` lists the game as an unchecked profile. Therefore the port must be treated as experimental until a real Android port and gameplay test confirm otherwise.

A successful source build or a successful package-generation step alone does not prove that the game boots or is playable.

## 5. Keep personal game data private

Use only your own game dump and your own console keys. Keep NSP/XCI/NSZ/XCZ files, `prod.keys`, firmware, RomFS, DLC, saves and generated game data packs off GitHub, Actions logs and public artifacts. GitHub Actions in this repository validates source code and metadata only.
