# ComT-Deluxe

**ComT-Deluxe** is a single-game Android launcher project for **Mario Kart 8 Deluxe**. Its technical base is [nx2Arm](https://github.com/zFitness/nx2arm), which already provides the on-device porting pipeline, game library, Vulkan-driver management and game export.

This repository is intended to become a focused edition: the ComT-Deluxe home screen should guide the user through Mario Kart 8 Deluxe only, rather than presenting a general multi-game catalogue.

> This repository contains source code and compatibility metadata only. It does not contain the game, firmware, keys, saves or extracted copyrighted assets.

## Intended phone flow

1. **Folder Games** — choose the user's own game dump and any matching updates/DLC.
2. **Port Game** — run nx2Arm's porter on the Android device and show progress.
3. **Library** — show the processed Mario Kart 8 Deluxe entry only.
4. **Vulkan Drivers** — manage available Vulkan drivers and select a compatible driver such as Turnip on Adreno.
5. **Play / Export APK** — launch the port, and where supported export it as a separately installable game APK.

The ComT-Deluxe patch now customizes the upstream Android source: it brands the app, filters the library to Mario Kart 8 Deluxe, removes the multi-game profile-list shortcut from the Builds screen, and blocks starting a port unless the inspected Title ID matches. The patch is applied to the pinned submodule by `scripts/apply-comt-patch.py` and checked in GitHub Actions. This is source integration, not yet a compiled or device-tested APK.

## Mario Kart 8 Deluxe profile

| Field | Current source data |
|---|---|
| Title ID | `0100152000022000` |
| Profile version | 4.0.0 |
| Android profile status | Experimental / not yet adapted in the pinned profile |
| Target device for testing | POCO F7 Ultra, Snapdragon 8 Elite, Adreno 830 |

The pinned nx2Arm profile contains `game.tsv` and shader metadata, but does **not** contain `android.tsv`. The upstream checklist therefore lists Mario Kart 8 Deluxe as a profile, not as an Android port confirmed playable. ComT-Deluxe must keep it marked experimental until an actual Android build and gameplay test pass.

## Engine source

- Repository: [zFitness/nx2arm](https://github.com/zFitness/nx2arm)
- Pinned release: `v0.4.1-alpha04`
- Pinned commit: `bc662db87ce50b71b6ba3347a7d7e277a032fc60`
- Submodule path: `vendor/nx2arm`
- License: GPL-3.0-or-later for the nx2Arm codebase, with third-party components retaining their own licenses.

The release includes standalone game-APK export after a game has been ported. That export is distinct from the ComT-Deluxe launcher APK.

## Build and test

See [BUILDING.md](BUILDING.md). GitHub Actions validates source integration and metadata only. It must never receive personal game dumps, `prod.keys`, firmware or generated game data packs.

## Legal and privacy boundaries

Use only game files and keys obtained from your own console and keep them on your own device. Never commit or upload NSP/XCI/NSZ/XCZ files, `prod.keys`, firmware, RomFS, DLC, private saves or generated packs. ComT-Deluxe is not affiliated with Nintendo.


## Current implementation branch

The `comt-single-game-ui` branch contains the current ComT customization. The earlier `nx2arm-single-game` branch remains the engine-integration milestone.
