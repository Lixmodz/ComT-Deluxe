#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PN="$ROOT/vendor/peanuts-native"
TITLE_ID="0100152000022000"
PROFILE="$PN/dm/games/$TITLE_ID/game.tsv"
ANDROID_APP="$PN/android/app"
VALIDATOR="$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/PeanutsNativeArtifactValidator.kt"
TEST="$ROOT/app/src/test/java/com/lixmodz/comtdeluxe/PeanutsNativeArtifactValidatorTest.kt"
STAGE_CHECK="$ROOT/scripts/verify-peanuts-ondevice-stage.sh"
fail() { echo "ERROR: $*" >&2; exit 1; }

echo "[1/6] Checking the pinned Peanuts Native source..."
[[ -d "$PN/.git" || -f "$PN/.git" ]] || fail "Peanuts Native submodule is not initialized."
EXPECTED="1dcca1655e777e1a9b49eac05f1b83c46c879e5e"
ACTUAL="$(git -C "$PN" rev-parse HEAD)"
[[ "$ACTUAL" == "$EXPECTED" ]] || fail "Unexpected Peanuts Native revision: $ACTUAL"

echo "[2/6] Checking the Mario Kart 8 Deluxe profile..."
[[ -s "$PROFILE" ]] || fail "Missing Peanuts Native game profile."
grep -q $'^title_id\t'$TITLE_ID "$PROFILE" || fail "Profile title ID mismatch."
grep -q $'^package\tv1507328$' "$PROFILE" || fail "Expected profile package version v1507328 (4.0.1)."
grep -q $'^shader_versions\tv1441792 v1507328$' "$PROFILE" || fail "Expected both supported shader versions."

echo "[3/6] Checking the Android build pipeline sources..."
for path in \
  "$ANDROID_APP/src/main/java/dev/nxnative/android/Nup.java" \
  "$ANDROID_APP/src/main/java/dev/peanuts/build/BuildService.java" \
  "$ANDROID_APP/src/main/java/dev/peanuts/build/Prepare.java" \
  "$PN/android/app/src/ondevice/java/dev/nxnative/android/PackService.java" \
  "$PN/android/host/CMakeLists.txt" \
  "$PN/android/ondevice/build.sh" \
  "$PN/scripts/pack_android.py"; do
  [[ -s "$path" ]] || fail "Missing Peanuts Native pipeline component: ${path#"$PN/"}"
done

echo "[4/6] Checking the dedicated Android native host and on-device packer..."
grep -q 'add_subdirectory(.*android/host\|add_subdirectory(.*host' "$ANDROID_APP/src/main/cpp/CMakeLists.txt" || fail "Android JNI build does not include the native host."
grep -q 'libnxpack.so' "$PN/android/ondevice/build.sh" || fail "On-device packer stage does not build libnxpack.so."
grep -q 'pack_android.py' "$PN/android/README.md" || fail "Upstream Android packer instructions are missing."

echo "[5/6] Checking WAA's real-artifact readiness gate..."
[[ -s "$VALIDATOR" ]] || fail "WAA Peanuts Native artifact validator is missing."
[[ -s "$TEST" ]] || fail "WAA Peanuts Native artifact validator tests are missing."
[[ -s "$STAGE_CHECK" ]] || fail "The on-device packer stage verifier is missing."
grep -q 'pack.tsv' "$VALIDATOR" || fail "Validator does not inspect the upstream pack manifest."
grep -q 'simulated' "$VALIDATOR" || fail "Validator does not reject simulated packs."
grep -q 'libnxhost_' "$VALIDATOR" || fail "Validator does not require the ARM64 host."
grep -q 'libnxlaunch_' "$VALIDATOR" || fail "Validator does not require the JNI launcher."
grep -q 'libnximport.so' "$VALIDATOR" || fail "Validator does not require the JNI importer."
grep -q 'NX_GAMES=0100152000022000' "$ROOT/.github/workflows/android-apk.yml" || fail "The Android native build is not pinned to Mario Kart 8 Deluxe."
grep -q 'WAA-peanuts-native-mk8d-arm64-runtime' "$ROOT/.github/workflows/android-apk.yml" || fail "The ARM64 runtime artifact is not staged for APK packaging."
grep -q 'libnximport.so' "$ROOT/.github/workflows/android-apk.yml" || fail "The APK workflow does not stage the importer library."
grep -q "build-peanuts-native-ondevice-packer:" "$ROOT/.github/workflows/android-apk.yml" || fail "CI does not build the on-device packer."
grep -q "ondevice-stage.sh" "$ROOT/.github/workflows/android-apk.yml" || fail "CI does not use the pinned Linux on-device-stage wrapper."
grep -q "verify-peanuts-ondevice-stage.sh" "$ROOT/.github/workflows/android-apk.yml" || fail "CI does not verify the on-device packer stage."
grep -q "Download verified Peanuts Native on-device packer stage" "$ROOT/.github/workflows/android-apk.yml" || fail "The APK job does not download the verified on-device packer."
grep -q 'STAGE="$GITHUB_WORKSPACE/build/peanuts-ondevice/stage"' "$ROOT/.github/workflows/android-apk.yml" || fail "The APK job does not stage the verified on-device Python/tools payload outside source assets."
grep -q 'build/peanuts-ondevice/stage' "$ROOT/peanuts-runtime/build.gradle.kts" || fail "The Peanuts runtime module does not package the verified on-device stage."
grep -q 'packPython' "$ROOT/peanuts-runtime/build.gradle.kts" || fail "The Peanuts runtime module does not create python.zip."
grep -q 'packTools' "$ROOT/peanuts-runtime/build.gradle.kts" || fail "The Peanuts runtime module does not create tools.zip."
grep -q "libpython3.14.so" "$ROOT/.github/workflows/android-apk.yml" || fail "The APK job does not stage the on-device Python shared library."
grep -q "unzip -l \"\$APK\"" "$ROOT/.github/workflows/android-apk.yml" || fail "The APK workflow does not verify packaged Peanuts Native entries."

echo "[6/6] Checking the mirrored WAA profile..."
WAA_PROFILE="$ROOT/app/src/main/assets/profiles/mario-kart-8-deluxe/peanuts-game.tsv"
[[ -s "$WAA_PROFILE" ]] || fail "WAA's pinned Peanuts profile asset is missing."
cmp -s "$PROFILE" "$WAA_PROFILE" || fail "WAA profile asset differs from the pinned upstream profile."

echo "OK: source, profile, and strict artifact-readiness gate are present."
echo "NOTE: WAA's upstream Android adapter is wired in source; the final APK build and on-device end-to-end validation are still required."
