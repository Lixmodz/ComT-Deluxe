# DRAGON BALL: Sparking! ZERO — nx2ARM rolling profile integration

## Rolling profile supplied for this branch

The user-provided `nx2arm-profiles-rolling-r1` bundle identifies source commit
`cedaee93d1736c6098d67eb9f846486ba6e2acb5` and contains 219 game profiles.
The Sparking! ZERO entry is `010035F022078000`.

Vendored in this branch:

- `profiles/nx2arm-rolling/010035F022078000/README.md`
- `profiles/nx2arm-rolling/010035F022078000/game.tsv`

The game profile describes update 2.0.76 (v327680), Unreal Engine 5.1.1,
NVN, CRIWARE, IoStore/Pak, memory layout, shader groups, depth mode and frame
rate behavior. The archive also contains shader analysis tables, but those
larger analysis artifacts are not vendored in this branch.

## What the source actually proves

The rolling README documents Mac testing through the tutorial battle, with
sound and observations at 60 and 120 fps. It explicitly leaves later gameplay
untested and says no iPhone IPA was built.

**There is no `010035F022078000/android.tsv` in the supplied bundle.**
Therefore this data is not an Android port profile. The Mac testing notes and
game.tsv values must not be presented as Android settings or proof of Android
playability.

## Integration boundary

- Keep Mario Kart 8 Deluxe's existing profile, saved state and launch validation isolated.
- Keep Sparking! ZERO keyed by `010035F022078000`.
- Do not pass Sparking! ZERO to the Mario Kart-specific preparation/validation path.
- Do not automatically launch a Sparking! ZERO package while Android support is unverified.
- Do not invent Android tuning values or copy values from another game's android.tsv.
- A compile or profile parse is not a successful game test.

## Next technical gate

A genuine Android adaptation needs an Android-specific profile and confirmed
runtime support for this game's Unreal/NVN/shader/memory requirements. Until
that exists, the app must report the title as profile-imported but Android
unsupported/unverified, rather than offering a misleading playable state.

## Local files

All game content, firmware, keys, generated data and saves remain on the user's
device. The repository and CI must never receive private game dumps or keys.
