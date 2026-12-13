# Android profile integration notes

ComT-Deluxe is a single-title Android app for Mario Kart 8 Deluxe (0100152000022000).

## Profile source

`mario-kart-8-deluxe/android.tsv` is adapted from [shirai91/nx2android PR #146](https://github.com/shirai91/nx2android/pull/146), source commit `b4f797d`. The upstream profile was tested on a Galaxy S24 Ultra (Snapdragon 8 Gen 3 / Adreno 750), handheld mode. Its author reports that the GPU optimizations were not soak-tested for 30 minutes.

## Important compatibility boundary

The profile format belongs to nx2android's Android host (`nxnative/dm/android`). DroidPlay Core v0.8.14 is a different codebase and does not automatically consume this file. Do not copy these rows into DroidPlay's runtime environment without implementing and validating a profile adapter.

DroidPlay Core v0.8.14 separately documents Mario Kart 8 Deluxe running on a OnePlus Pad 3 with Snapdragon 8 Elite / Adreno 830, Android 16: two demo races and two 50cc races at 60 fps, with about 2.6 GB maximum resident memory in its log. Its Android build flow uses host-side preprocessing (`build_android_from_nsp.py --game-apk`), so that pipeline does not satisfy ComT-Deluxe's intended on-device workflow.

## Next integration work

1. Port or adapt nx2Arm's on-device toolchain and port pipeline into the Android app's private runtime environment.
2. Decide on one compatible Android host/runtime: do not combine nx2android and DroidPlay internals by filename or environment-variable assumptions.
3. Add a profile adapter for this title and map only verified settings to the selected host.
4. Implement local input validation, progress reporting, resumable preparation, and a persistent prepared-state manifest.
5. Launch the game only after the runtime validates the generated data pack and APK; on later launches, revalidate and start directly.
6. Test on the target POCO F7 Ultra / Adreno 830, including a sustained gameplay run and cold restart.

## User data

Game dumps, firmware, keys, generated RomFS/data packs, and saves must remain on the device. Never commit them or upload them to CI artifacts.
