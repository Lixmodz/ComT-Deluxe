# DRAGON BALL: Sparking! ZERO — nx2ARM Android integration

## What the pinned engine already has

The nx2ARM submodule pinned by this branch contains:

- Game profile: `nxnative/dm/games/010035F022078000/game.tsv`
- Title ID: `010035F022078000`
- Upstream game version documented: `2.0.76`
- Detailed Mac testing notes, including a tutorial battle.

The upstream profile notes describe Unreal Engine 5.1.1, encrypted IoStore/Pak content, NVN, CRIWARE, and game-specific memory, shader, depth and frame-rate settings. These are upstream engine facts, not Android tuning instructions.

## Android compatibility boundary

At the pinned nx2ARM commit `ac679f3aa1a3d6b41d590e409c692a04e8734bf5`, the Sparking! ZERO profile has **no `android.tsv`**. The upstream port checklist therefore lists it as unported for Android.

The Mac tutorial test does not establish Android compatibility. This branch must not:

- copy Mario Kart 8 Deluxe settings into Sparking! ZERO;
- label Sparking! ZERO as playable;
- automatically launch a package merely because its folder exists;
- claim that compiling ComT proves the game runs.

## Integration plan

1. Keep Mario Kart 8 Deluxe's existing profile, saved state and launch validation isolated.
2. Add a separate Sparking! ZERO profile keyed by `010035F022078000`.
3. Route preparation and saved package validation by the selected title ID.
4. Keep Sparking! ZERO marked experimental until an Android-specific profile exists.
5. Test preparation, first launch, title screen and sustained gameplay on the target device before changing its status.

## Local files

All game content, firmware, keys, generated data and saves remain on the user's device. The repository and CI must never receive private game dumps or keys.
