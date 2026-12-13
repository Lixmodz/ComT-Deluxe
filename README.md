# ComT-Deluxe

**ComT-Deluxe** is a portrait Android launcher dedicated to **Mario Kart 8 Deluxe**. It uses the real on-device preparation and Vulkan runtime pipeline from [nx2Arm](https://github.com/zFitness/nx2arm), customized to expose only this one game.

## Intended app flow

1. **Folder Game** — choose your own Mario Kart 8 Deluxe game dump.
2. **Automatic preparation** — ComT-Deluxe runs the nx2Arm porter on the device and shows its progress.
3. **Automatic launch** — after a successful preparation, the game opens. On later launches from the app icon, the remembered prepared game is opened directly.
4. **Game menu** — the in-game menu provides 720p / 1080p mode, Fit / Full screen / Stretched display modes, and performance-counter controls.
5. **Tools and settings** — a portrait settings page provides separate categories for Vulkan Drivers, prod.keys + Firmware, storage and ⚙ settings.

## In-game display and performance

The upstream Android runtime already provides:
- **Resolution mode:** Handheld (720p) and Docked (1080p).
- **Display mode:** Fit (keeps the aspect ratio), Fill (fills the display), and Stretch (stretches the picture).
- **Performance counter:** FPS, combined CPU/GPU chip temperature (the hottest readable CPU/GPU thermal zone), battery temperature, Vulkan driver, and frame-time graph.

Separate CPU and GPU utilization percentages are **not** exposed by the current upstream Android overlay. ComT-Deluxe must not display invented readings.

## Mario Kart 8 Deluxe profile status

| Field | Current source data |
|---|---|
| Title ID | `0100152000022000` |
| Profile version | 4.0.0 |
| Android profile status | Experimental / not confirmed playable |
| Target test device | POCO F7 Ultra, Snapdragon 8 Elite, Adreno 830 |

The pinned profile contains game and shader metadata but no `android.tsv`. A successful APK build does not prove the game is playable. The port must be prepared, installed and tested on a device before this status can change.

## Engine source

- Repository: [zFitness/nx2arm](https://github.com/zFitness/nx2arm)
- Pinned upstream commit: `ac679f3aa1a3d6b41d590e409c692a04e8734bf5`
- Submodule path: `vendor/nx2arm`
- License: GPL-3.0-or-later for nx2Arm, with third-party components retaining their own licenses.

The ComT patch filters the app to Mario Kart 8 Deluxe, blocks other Title IDs, packages only this game's profile, changes the launcher and in-game menu to violet, adds the Folder Game entry, and adapts settings navigation for portrait screens.

## User-provided files

The app has import locations for the user's own `prod.keys` and firmware. This repository and its releases never contain game dumps, keys, firmware, DLC, saves or generated copyrighted game data. Do not upload these files to GitHub Actions or commit them to the repository.

## Build and verification

GitHub Actions builds the launcher APK and the Mario Kart 8 Deluxe profile package. Device testing is still required to verify automatic preparation, automatic launch, graphics modes, drivers and gameplay. The project must not be described as finished until those checks pass.
