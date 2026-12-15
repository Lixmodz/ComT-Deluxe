# DRAGON BALL: Sparking! ZERO — nx2ARM integration

## Profile already present in the base

The supplied `nx2arm-profiles-rolling-r1` bundle identifies source commit
`cedaee93d1736c6098d67eb9f846486ba6e2acb5`. The Sparking! ZERO title ID is
`010035F022078000`, and its `game.tsv` is included in the pinned nx2ARM tree
and copied into this repository under `profiles/nx2arm-rolling/`.

The game profile describes update 2.0.76 (v327680), Unreal Engine 5.1.1,
NVN, CRIWARE, IoStore/Pak, memory layout, shader groups, depth mode and frame
rate behavior. The rolling README documents Mac testing through the tutorial
battle; that is not evidence of Android playability.

## How ComT uses the existing engine

ComT now selects either Mario Kart 8 Deluxe (`0100152000022000`) or
Sparking! ZERO (`010035F022078000`). Both use the same integrated
`PortService.start` / nx2ARM preparation pipeline. The engine scans the
selected game content, resolves its Title ID, and loads the matching
`game.tsv`.

For a title with a game profile but no Android profile, nx2ARM's
`--experimental` path creates a temporary experimental `android.tsv`
inside its build workspace. ComT already starts the preparation service with
the experimental flag enabled. Therefore a manually authored Sparking
`android.tsv` is not a prerequisite for attempting preparation.

## What remains unverified

- The supplied profile's Mac test notes do not prove Android compatibility.
- A successful preparation/package validation does not prove the game reaches
  its title screen or gameplay on Android.
- The Sparking! ZERO package must be validated against its own Title ID and
  must never be launched as Mario Kart.
- Keep each game's selected source folder and prepared package separate.
- Do not claim Android playability until tested on-device.

## Local files

Game content, firmware, keys, generated data and saves remain on the user's
device. The repository and CI must never receive private game dumps or keys.
