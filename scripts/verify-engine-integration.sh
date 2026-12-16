#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
NX2ARM="$ROOT/vendor/nx2arm"
TITLE_ID="01008C8012920000"
PROFILE="$NX2ARM/nxnative/dm/games/$TITLE_ID"
CANDIDATE="$ROOT/app/src/main/assets/profiles/dying-light-platinum-edition/android.tsv"
fail() { echo "ERROR: $*" >&2; exit 1; }

echo "[1/5] Checking pinned Nx2Arm..."
[[ -f "$NX2ARM/porter/phone_cli.py" ]] || fail "Missing phone porter CLI."
[[ -f "$NX2ARM/porter/phone_port.py" ]] || fail "Missing Android port pipeline."
[[ -f "$NX2ARM/android/app/src/main/java/com/nx/android/PortService.kt" ]] || fail "Missing Android PortService."
[[ -f "$NX2ARM/packaging/android-apk/build_apk.sh" ]] || fail "Missing Android APK builder."
EXPECTED="ac679f3aa1a3d6b41d590e409c692a04e8734bf5"
ACTUAL="$(git -C "$NX2ARM" rev-parse HEAD)"
[[ "$ACTUAL" == "$EXPECTED" ]] || fail "Nx2Arm revision mismatch: $ACTUAL"

echo "[2/5] Checking Dying Light profile..."
[[ -f "$PROFILE/game.tsv" ]] || fail "Nx2Arm has no game.tsv for $TITLE_ID."
grep -q "title_id[[:space:]]\+$TITLE_ID" "$PROFILE/game.tsv" || fail "Upstream title ID mismatch."
[[ -f "$PROFILE/android.tsv" ]] || fail "Nx2Arm has no Android profile for Dying Light."
[[ -f "$CANDIDATE" ]] || fail "Missing ComT Dying Light profile asset."
grep -q '^status[[:space:]]\+playable$' "$PROFILE/android.tsv" || fail "Upstream profile is not marked playable."
grep -q '^status[[:space:]]\+playable$' "$CANDIDATE" || fail "ComT profile is not marked playable."
grep -q '^env[[:space:]]\+DM_MOVIE_TRUST_FRAME_BUFFER=1$' "$CANDIDATE" || fail "Missing Dying Light movie-buffer setting."
grep -q '^env[[:space:]]\+DM_GPU_TURBO=need$' "$CANDIDATE" || fail "Missing Dying Light GPU governor setting."

echo "[3/5] Checking real Nx2Arm Android runtime integration..."
grep -q 'Stage Nx2Arm Android source and resources in ComT app' "$ROOT/.github/workflows/android-apk.yml" || fail "Workflow does not stage Nx2Arm Android sources."
grep -q 'applicationId = "com.lixmodz.comtdeluxe.dyinglight"' "$ROOT/app/build.gradle.kts" || fail "Dying Light package ID is not independent."
grep -q 'android:label="Dying Light: Platinum Edition"' "$ROOT/app/src/main/AndroidManifest.xml" || fail "Manifest app label is incorrect."
grep -q 'android:name=".NxApp"' "$ROOT/app/src/main/AndroidManifest.xml" || fail "Missing Hilt application."
grep -q 'android:name=".PortService"' "$ROOT/app/src/main/AndroidManifest.xml" || fail "Missing port service."
grep -q 'PortService.start(' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "ComT does not call PortService."
grep -q 'driverRepository.install' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "Driver import path missing."
grep -q 'firmwareRepository.unpack' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "Firmware import path missing."
grep -q 'vulkanDriver = driverPath' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "Selected Vulkan driver is not passed to runtime."
grep -q 'const val DRIVER = "driver"' "$NX2ARM/android/app/src/main/java/com/nx/android/PortService.kt" || fail "Driver bridge missing from PortService."
grep -q -- '--vulkan-driver' "$NX2ARM/android/app/src/main/java/com/nx/android/data/PortRunner.kt" || fail "PortRunner does not pass Vulkan driver."
grep -q 'GameShortcuts.ACTION' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "Game launch routing missing."
grep -q 'copyDocumentTree' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "SAF folder import missing."
grep -q 'nx2a-data.json' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "Prepared package manifest validation missing."
grep -Fq 'isValidDyingLightPack(File(preparedPack))' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "Direct launch does not validate Dying Light package."
grep -Fq 'private const val DYING_LIGHT_TITLE_ID = "01008C8012920000"' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "Dying Light title ID constant is incorrect."
grep -Fq '.putExtra(GameShortcuts.EXTRA_TITLE_ID, DYING_LIGHT_TITLE_ID)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "Dying Light title ID is not sent to runtime."

echo "[4/5] Checking controller theme and profile parser..."
THEME="$NX2ARM/nxnative/dm/android/themes/smo"
[[ -f "$THEME/phone.dc.html" && -f "$THEME/tablet.dc.html" ]] || fail "Missing controller theme artboards."
grep -q 'COMT_ODY_GLASS_BEGIN' "$THEME/phone.dc.html" || fail "Phone controller style was not applied."
grep -q 'COMT_ODY_GLASS_BEGIN' "$THEME/tablet.dc.html" || fail "Tablet controller style was not applied."
[[ -s "$THEME/phone.png" && -s "$THEME/tablet.png" && -s "$THEME/theme.tsv" ]] || fail "Controller theme atlases were not rendered."
grep -Fq 'DyingLightProfile.load(context)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "UI does not load Dying Light profile."
grep -Fq 'profiles/dying-light-platinum-edition/android.tsv' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/DyingLightProfile.kt" || fail "Profile parser points to wrong asset."
if grep -q -- '--payload-ref HEAD' "$ROOT/.github/workflows/android-apk.yml"; then
  fail "Payload archive omits local Nx2Arm patches."
fi

echo "[5/5] Checking repository safety..."
if git -C "$ROOT" ls-files | grep -E '(^|/)(prod\.keys|.*\.(nsp|xci|nsz|xcz|nup|romfs))$' >/dev/null; then
  fail "Private game dumps or keys are tracked."
fi
echo "Dying Light integration checks passed. Final compatibility still requires a phone test."
