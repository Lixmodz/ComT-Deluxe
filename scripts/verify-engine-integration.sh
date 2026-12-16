#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
NX2ARM="$ROOT/vendor/nx2arm"
TITLE_ID="0100000000010000"
PROFILE="$NX2ARM/nxnative/dm/games/$TITLE_ID"
CANDIDATE="$ROOT/app/src/main/assets/profiles/super-mario-odyssey/android.tsv"
fail() { echo "ERROR: $*" >&2; exit 1; }

echo "[1/5] Comprobando Nx2Arm fijado..."
[[ -f "$NX2ARM/.git" || -d "$NX2ARM/.git" ]] || fail "Submódulo Nx2Arm no inicializado."
[[ -f "$NX2ARM/porter/phone_cli.py" ]] || fail "Falta el CLI del preparador en el teléfono."
[[ -f "$NX2ARM/porter/phone_port.py" ]] || fail "Falta el pipeline de portabilidad Android."
[[ -f "$NX2ARM/android/app/src/main/java/com/nx/android/PortService.kt" ]] || fail "Falta el servicio Android de portabilidad."
[[ -f "$NX2ARM/packaging/android-apk/build_apk.sh" ]] || fail "Falta el constructor del APK Android."
EXPECTED="ac679f3aa1a3d6b41d590e409c692a04e8734bf5"
ACTUAL="$(git -C "$NX2ARM" rev-parse HEAD)"
[[ "$ACTUAL" == "$EXPECTED" ]] || fail "Nx2Arm no está en el commit fijado: $ACTUAL"

echo "[2/5] Comprobando perfil del juego..."
[[ -f "$PROFILE/game.tsv" ]] || fail "Nx2Arm no contiene game.tsv para $TITLE_ID."
grep -q "title_id[[:space:]]\+$TITLE_ID" "$PROFILE/game.tsv" || fail "Title ID del perfil incorrecto."
if [[ -f "$PROFILE/android.tsv" ]]; then
  echo "Perfil Android upstream presente."
else
  echo "AVISO: falta android.tsv en Nx2Arm; el juego aún no está portado en esta revisión."
fi
[[ -f "$CANDIDATE" ]] || fail "Falta el perfil candidato guardado en ComT."
grep -q '^status[[:space:]]\+playable$' "$CANDIDATE" || fail "El perfil externo debe permanecer marcado playable."
grep -q '^package[[:space:]]\+org.nx2a.supermarioodyssey$' "$CANDIDATE" || fail "Paquete candidato incorrecto."

echo "[3/6] Comprobando que el runtime Android real está dentro de ComT..."
[[ -f "$NX2ARM/android/app/src/main/java/com/nx/android/PortService.kt" ]] || fail "No existe PortService Kotlin en Nx2Arm."
grep -q 'Stage Nx2Arm Android source and resources in ComT app' "$ROOT/.github/workflows/android-apk.yml" || fail "El workflow no prepara las fuentes Android de Nx2Arm."
grep -q 'applicationId = "com.lixmodz.comtdeluxe"' "$ROOT/app/build.gradle.kts" || fail "El APK no usa el ID de ComT-Deluxe."
grep -q 'android:name=".NxApp"' "$ROOT/app/src/main/AndroidManifest.xml" || fail "Falta la aplicación Hilt de Nx2Arm."
grep -q 'android:name=".PortService"' "$ROOT/app/src/main/AndroidManifest.xml" || fail "Falta el servicio real de preparación."
grep -q 'PortService.start(' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "ComT no llama al servicio de portabilidad."
grep -q 'driverRepository.install' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "ComT no importa el driver seleccionado."
grep -q 'firmwareRepository.unpack' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "ComT no importa el firmware seleccionado."
grep -q 'vulkanDriver = driverPath' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "ComT no entrega el driver al preparador."
grep -q 'const val DRIVER = "driver"' "$NX2ARM/android/app/src/main/java/com/nx/android/PortService.kt" || fail "No se aplicó el puente de driver a PortService."
grep -q -- '--vulkan-driver' "$NX2ARM/android/app/src/main/java/com/nx/android/data/PortRunner.kt" || fail "PortRunner no transmite el driver Vulkan."
grep -q 'GameShortcuts.ACTION' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "ComT no enruta al lanzador del juego."
grep -q 'copyDocumentTree' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "ComT no copia Folder Game desde SAF al almacenamiento privado."
grep -q 'copyDocument(this@MainActivity' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "ComT no importa los recursos SAF al almacenamiento privado."
grep -q 'nx2a-data.json' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "ComT no valida el manifiesto del paquete preparado."
grep -q 'title_id' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "ComT no valida el Title ID del paquete preparado."
grep -Fq 'isValidOdysseyPack(File(preparedPack))' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "El inicio directo no comprueba que el paquete sea de Super Mario Odyssey."
grep -Fq 'private const val ODYSSEY_TITLE_ID = "0100000000010000"' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "El Title ID de Odyssey no está configurado."
grep -Fq '.putExtra(GameShortcuts.EXTRA_TITLE_ID, ODYSSEY_TITLE_ID)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "El inicio no envía el Title ID de Odyssey al runtime."
# Odyssey Glass is generated from both artboards and included in the per-game theme pack.
THEME="$NX2ARM/nxnative/dm/android/themes/smo"
[[ -f "$THEME/phone.dc.html" && -f "$THEME/tablet.dc.html" ]] || fail "Faltan los artboards Odyssey Glass."
grep -q 'COMT_ODY_GLASS_BEGIN' "$THEME/phone.dc.html" || fail "Falta el estilo Odyssey Glass para teléfono."
grep -q 'COMT_ODY_GLASS_BEGIN' "$THEME/tablet.dc.html" || fail "Falta el estilo Odyssey Glass para tablet."
[[ -s "$THEME/phone.png" && -s "$THEME/tablet.png" && -s "$THEME/theme.tsv" ]] || fail "No se generaron los atlas Odyssey Glass."
grep -q 'stick_zone=1' "$PROFILE/android.tsv" || fail "La zona táctil de cámara no está activada para Odyssey."
grep -q 'sprite.*phone.*stick_l' "$THEME/theme.tsv" || fail "El atlas de teléfono no contiene el stick izquierdo."
grep -q 'sprite.*tablet.*stick_l' "$THEME/theme.tsv" || fail "El atlas de tablet no contiene el stick izquierdo."
grep -q 'theme_render.py --only smo' "$ROOT/.github/workflows/android-apk.yml" || fail "El workflow no renderiza el tema Odyssey Glass."
if grep -q -- '--payload-ref HEAD' "$ROOT/.github/workflows/android-apk.yml"; then
  fail "El payload usa un git archive congelado y omite los parches locales de Nx2Arm."
fi

echo "[4/6] Comprobando el lector de perfil..."
grep -Fq 'SuperMarioOdysseyProfile.load(context)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "La UI no carga el perfil."
grep -Fq 'profiles/super-mario-odyssey/android.tsv' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MarioKartProfile.kt" || fail "El lector apunta a otro asset."

echo "[5/6] Comprobando seguridad del repositorio..."
if git -C "$ROOT" ls-files | grep -E '(^|/)(prod\.keys|.*\.(nsp|xci|nsz|xcz|nup|romfs))$' >/dev/null; then
  fail "Se detectaron archivos privados del juego versionados."
fi
echo "[6/6] Comprobaciones completadas."
echo "NOTA: la compilación integra el motor; la compatibilidad final de Super Mario Odyssey aún requiere prueba en el teléfono."
 "$PROFILE/android.tsv" || fail "La zona táctil de cámara no está activada para Odyssey."
grep -q 

echo "[4/6] Comprobando el lector de perfil..."
grep -Fq 'SuperMarioOdysseyProfile.load(context)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "La UI no carga el perfil."
grep -Fq 'profiles/super-mario-odyssey/android.tsv' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MarioKartProfile.kt" || fail "El lector apunta a otro asset."

echo "[5/6] Comprobando seguridad del repositorio..."
if git -C "$ROOT" ls-files | grep -E '(^|/)(prod\.keys|.*\.(nsp|xci|nsz|xcz|nup|romfs))$' >/dev/null; then
  fail "Se detectaron archivos privados del juego versionados."
fi
echo "[6/6] Comprobaciones completadas."
echo "NOTA: la compilación integra el motor; la compatibilidad final de Super Mario Odyssey aún requiere prueba en el teléfono."
^sprite\\tphone\\tstick_l' "$THEME/theme.tsv" || fail "El atlas de teléfono no contiene el stick izquierdo."
grep -q 

echo "[4/6] Comprobando el lector de perfil..."
grep -Fq 'SuperMarioOdysseyProfile.load(context)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "La UI no carga el perfil."
grep -Fq 'profiles/super-mario-odyssey/android.tsv' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MarioKartProfile.kt" || fail "El lector apunta a otro asset."

echo "[5/6] Comprobando seguridad del repositorio..."
if git -C "$ROOT" ls-files | grep -E '(^|/)(prod\.keys|.*\.(nsp|xci|nsz|xcz|nup|romfs))$' >/dev/null; then
  fail "Se detectaron archivos privados del juego versionados."
fi
echo "[6/6] Comprobaciones completadas."
echo "NOTA: la compilación integra el motor; la compatibilidad final de Super Mario Odyssey aún requiere prueba en el teléfono."
^sprite\\ttablet\\tstick_l' "$THEME/theme.tsv" || fail "El atlas de tablet no contiene el stick izquierdo."
echo "OK: el servicio Nx2Arm se compila dentro del APK dedicado."

echo "[4/6] Comprobando el lector de perfil..."
grep -Fq 'SuperMarioOdysseyProfile.load(context)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "La UI no carga el perfil."
grep -Fq 'profiles/super-mario-odyssey/android.tsv' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MarioKartProfile.kt" || fail "El lector apunta a otro asset."

echo "[5/6] Comprobando seguridad del repositorio..."
if git -C "$ROOT" ls-files | grep -E '(^|/)(prod\.keys|.*\.(nsp|xci|nsz|xcz|nup|romfs))$' >/dev/null; then
  fail "Se detectaron archivos privados del juego versionados."
fi
echo "[6/6] Comprobaciones completadas."
echo "NOTA: la compilación integra el motor; la compatibilidad final de Super Mario Odyssey aún requiere prueba en el teléfono."
