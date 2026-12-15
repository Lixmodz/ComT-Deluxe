#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
NX2ARM="$ROOT/vendor/nx2arm"
TITLE_ID="0100152000022000"
PROFILE="$NX2ARM/nxnative/dm/games/$TITLE_ID"
CANDIDATE="$ROOT/app/src/main/assets/profiles/mario-kart-8-deluxe/android.tsv"
fail() { echo "ERROR: $*" >&2; exit 1; }

echo "[0/7] Comprobando que WAA + Nx2Arm está activo y Peanuts Native no existe..."
[[ -f "$ROOT/scripts/patch-waa-runtime.py" ]] || fail "Falta el parche de marca WAA."
grep -q 'patch-waa-runtime.py' "$ROOT/.github/workflows/android-apk.yml" || fail "El workflow no aplica WAA 1.1."
for forbidden in \
  "$ROOT/peanuts-runtime" \
  "$ROOT/vendor/peanuts-native" \
  "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/PeanutsNativeArtifactValidator.kt" \
  "$ROOT/app/src/main/assets/profiles/mario-kart-8-deluxe/peanuts-game.tsv" \
  "$ROOT/docs/PEANUTS-NATIVE-INTEGRATION.md"; do
  [[ ! -e "$forbidden" ]] || fail "Quedó un componente Peanuts Native: $forbidden"
done
if git -C "$ROOT" ls-files | grep -i 'peanuts\|peanust' >/dev/null; then
  fail "Hay archivos Peanuts Native todavía versionados."
fi

echo "[1/7] Comprobando Nx2Arm fijado..."
[[ -f "$NX2ARM/.git" || -d "$NX2ARM/.git" ]] || fail "Submódulo Nx2Arm no inicializado."
[[ -f "$NX2ARM/porter/phone_cli.py" ]] || fail "Falta el CLI del preparador en el teléfono."
[[ -f "$NX2ARM/porter/phone_port.py" ]] || fail "Falta el pipeline de portabilidad Android."
[[ -f "$NX2ARM/nxnative/dm/tools/decomp.py" ]] || fail "Falta el módulo compartido decomp.py requerido por el lector UE5.1."
[[ -f "$NX2ARM/nxnative/dm/tools/aes.py" ]] || fail "Falta AES compatible con Android para el lector UE5.1."
grep -Fq "EMBEDDED_PROFILES = {'010035F022078000'}" "$NX2ARM/packaging/android-apk/build_assets.py" || fail "El APK no incluye el perfil Sparking! ZERO; se activaría el survey provisional."
grep -Fq "PROFILE_DIR = re.compile(r'^[0-9A-F]{16}
python3 -m py_compile "$NX2ARM/porter/phone_port.py" "$NX2ARM/nxnative/dm/tools/decomp.py" "$NX2ARM/nxnative/dm/tools/aes.py" "$NX2ARM/nxnative/dm/gfx/tools/shader_split.py" "$NX2ARM/nxnative/dm/gfx/tools/uepak_ue51.py"
PYTHONPATH="$NX2ARM/nxnative/dm/tools:${PYTHONPATH:-}" python3 -m unittest discover -s "$NX2ARM/tests" -p "test_android_aes.py"
[[ -f "$NX2ARM/android/app/src/main/java/com/nx/android/PortService.kt" ]] || fail "Falta el servicio Android de portabilidad."
[[ -f "$NX2ARM/packaging/android-apk/build_apk.sh" ]] || fail "Falta el constructor del APK Android."
EXPECTED="5a893d6974926b245c9b8a6f55c3036cec5b7ef1"
ACTUAL="$(git -C "$NX2ARM" rev-parse HEAD)"
[[ "$ACTUAL" == "$EXPECTED" ]] || fail "Nx2Arm no está en el commit fijado: $ACTUAL"

echo "[2/7] Comprobando perfil del juego..."
[[ -f "$PROFILE/game.tsv" ]] || fail "Nx2Arm no contiene game.tsv para $TITLE_ID."
grep -q "title_id[[:space:]]\+$TITLE_ID" "$PROFILE/game.tsv" || fail "Title ID del perfil incorrecto."
if [[ -f "$PROFILE/android.tsv" ]]; then
  echo "Perfil Android upstream presente."
else
  echo "AVISO: falta android.tsv en Nx2Arm; el juego aún no está portado en esta revisión."
fi
SPARKING_ID="010035F022078000"
SPARKING_PROFILE="$NX2ARM/nxnative/dm/games/$SPARKING_ID"
[[ -f "$SPARKING_PROFILE/game.tsv" ]] || fail "Nx2Arm no contiene game.tsv para Sparking! ZERO."
grep -Eq "^title_id[[:space:]]+$SPARKING_ID$" "$SPARKING_PROFILE/game.tsv" || fail "Title ID del perfil Sparking! ZERO incorrecto."
[[ -f "$NX2ARM/nxnative/dm/gfx/tools/uepak_ue51.py" ]] || fail "Falta el lector UE5.1 de PAK/IoStore."
grep -q 'ue51.shader_map_entries' "$NX2ARM/nxnative/dm/gfx/tools/shader_split.py" || fail "El separador no conecta el lector de shaders UE5.1."
grep -Fq "args[2][0] == UE_IO" "$NX2ARM/nxnative/dm/gfx/tools/shader_split.py" || fail "El separador no procesa export bundles IoStore."
grep -q "ue51.pak_shader_sources" "$NX2ARM/porter/phone_port.py" || fail "El pipeline Android no clasifica PAKs con el lector UE5.1."
grep -q "self.ue_archive_needed" "$NX2ARM/porter/phone_port.py" || fail "El pipeline Android no distingue shaders inline de shader archives."
grep -q "inline_iostore" "$NX2ARM/porter/phone_port.py" || fail "El pipeline Android no detecta export bundles IoStore inline."
[[ -f "$CANDIDATE" ]] || fail "Falta el perfil candidato guardado en ComT."
grep -q '^status[[:space:]]\+experimental$' "$CANDIDATE" || fail "El perfil externo debe permanecer marcado experimental."
grep -q '^package[[:space:]]\+org.nx2a.t0100152000022000$' "$CANDIDATE" || fail "Paquete candidato incorrecto."

echo "[3/7] Comprobando que el runtime Android real está dentro de ComT..."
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
grep -q 'isValidPack(File(preparedPack), selectedTitleId)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "El inicio directo no valida el paquete contra el Title ID seleccionado."
echo "OK: el servicio Nx2Arm se compila dentro del APK dedicado."

echo "[4/7] Comprobando el lector de perfil..."
grep -q 'MarioKartProfile.load(context)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "La UI no carga el perfil de Mario Kart."
grep -q 'SPARKING_ZERO_TITLE_ID = "010035F022078000"' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "Falta el Title ID de Sparking! ZERO."
grep -q 'launchGame(titleId: String)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "El lanzador no admite Title ID dinámico."
grep -q 'game_folder_\$activeTitleId' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "Las carpetas no se guardan por juego."
[[ -f "$NX2ARM/nxnative/dm/games/010035F022078000/game.tsv" ]] || fail "Nx2Arm no contiene el perfil base de Sparking! ZERO."
grep -q 'profiles/mario-kart-8-deluxe/android.tsv' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MarioKartProfile.kt" || fail "El lector apunta a otro asset."

echo "[5/7] Comprobando seguridad del repositorio..."
if git -C "$ROOT" ls-files | grep -E '(^|/)(prod\.keys|.*\.(nsp|xci|nsz|xcz|nup|romfs))$' >/dev/null; then
  fail "Se detectaron archivos privados del juego versionados."
fi
echo "[6/7] Comprobaciones completadas."
echo "[7/7] WAA + Nx2Arm verificado; sin Peanuts Native."
echo "NOTA: la compilación integra el motor; Mario Kart 8 Deluxe y Sparking! ZERO siguen sujetos a pruebas reales en el teléfono."
)" "$NX2ARM/packaging/android-apk/build_assets.py" || fail "El filtro de perfiles Android está mal formado."
grep -Fq "if game_id not in EMBEDDED_PROFILES" "$NX2ARM/packaging/android-apk/build_assets.py" || fail "El empaquetador no conserva solo el perfil Sparking! ZERO."
python3 -m py_compile "$NX2ARM/porter/phone_port.py" "$NX2ARM/nxnative/dm/tools/decomp.py" "$NX2ARM/nxnative/dm/tools/aes.py" "$NX2ARM/nxnative/dm/gfx/tools/shader_split.py" "$NX2ARM/nxnative/dm/gfx/tools/uepak_ue51.py"
PYTHONPATH="$NX2ARM/nxnative/dm/tools:${PYTHONPATH:-}" python3 -m unittest discover -s "$NX2ARM/tests" -p "test_android_aes.py"
[[ -f "$NX2ARM/android/app/src/main/java/com/nx/android/PortService.kt" ]] || fail "Falta el servicio Android de portabilidad."
[[ -f "$NX2ARM/packaging/android-apk/build_apk.sh" ]] || fail "Falta el constructor del APK Android."
EXPECTED="5a893d6974926b245c9b8a6f55c3036cec5b7ef1"
ACTUAL="$(git -C "$NX2ARM" rev-parse HEAD)"
[[ "$ACTUAL" == "$EXPECTED" ]] || fail "Nx2Arm no está en el commit fijado: $ACTUAL"

echo "[2/7] Comprobando perfil del juego..."
[[ -f "$PROFILE/game.tsv" ]] || fail "Nx2Arm no contiene game.tsv para $TITLE_ID."
grep -q "title_id[[:space:]]\+$TITLE_ID" "$PROFILE/game.tsv" || fail "Title ID del perfil incorrecto."
if [[ -f "$PROFILE/android.tsv" ]]; then
  echo "Perfil Android upstream presente."
else
  echo "AVISO: falta android.tsv en Nx2Arm; el juego aún no está portado en esta revisión."
fi
SPARKING_ID="010035F022078000"
SPARKING_PROFILE="$NX2ARM/nxnative/dm/games/$SPARKING_ID"
[[ -f "$SPARKING_PROFILE/game.tsv" ]] || fail "Nx2Arm no contiene game.tsv para Sparking! ZERO."
grep -Eq "^title_id[[:space:]]+$SPARKING_ID$" "$SPARKING_PROFILE/game.tsv" || fail "Title ID del perfil Sparking! ZERO incorrecto."
[[ -f "$NX2ARM/nxnative/dm/gfx/tools/uepak_ue51.py" ]] || fail "Falta el lector UE5.1 de PAK/IoStore."
grep -q 'ue51.shader_map_entries' "$NX2ARM/nxnative/dm/gfx/tools/shader_split.py" || fail "El separador no conecta el lector de shaders UE5.1."
grep -Fq "args[2][0] == UE_IO" "$NX2ARM/nxnative/dm/gfx/tools/shader_split.py" || fail "El separador no procesa export bundles IoStore."
grep -q "ue51.pak_shader_sources" "$NX2ARM/porter/phone_port.py" || fail "El pipeline Android no clasifica PAKs con el lector UE5.1."
grep -q "self.ue_archive_needed" "$NX2ARM/porter/phone_port.py" || fail "El pipeline Android no distingue shaders inline de shader archives."
grep -q "inline_iostore" "$NX2ARM/porter/phone_port.py" || fail "El pipeline Android no detecta export bundles IoStore inline."
[[ -f "$CANDIDATE" ]] || fail "Falta el perfil candidato guardado en ComT."
grep -q '^status[[:space:]]\+experimental$' "$CANDIDATE" || fail "El perfil externo debe permanecer marcado experimental."
grep -q '^package[[:space:]]\+org.nx2a.t0100152000022000$' "$CANDIDATE" || fail "Paquete candidato incorrecto."

echo "[3/7] Comprobando que el runtime Android real está dentro de ComT..."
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
grep -q 'isValidPack(File(preparedPack), selectedTitleId)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "El inicio directo no valida el paquete contra el Title ID seleccionado."
echo "OK: el servicio Nx2Arm se compila dentro del APK dedicado."

echo "[4/7] Comprobando el lector de perfil..."
grep -q 'MarioKartProfile.load(context)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "La UI no carga el perfil de Mario Kart."
grep -q 'SPARKING_ZERO_TITLE_ID = "010035F022078000"' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "Falta el Title ID de Sparking! ZERO."
grep -q 'launchGame(titleId: String)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "El lanzador no admite Title ID dinámico."
grep -q 'game_folder_\$activeTitleId' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "Las carpetas no se guardan por juego."
[[ -f "$NX2ARM/nxnative/dm/games/010035F022078000/game.tsv" ]] || fail "Nx2Arm no contiene el perfil base de Sparking! ZERO."
grep -q 'profiles/mario-kart-8-deluxe/android.tsv' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MarioKartProfile.kt" || fail "El lector apunta a otro asset."

echo "[5/7] Comprobando seguridad del repositorio..."
if git -C "$ROOT" ls-files | grep -E '(^|/)(prod\.keys|.*\.(nsp|xci|nsz|xcz|nup|romfs))$' >/dev/null; then
  fail "Se detectaron archivos privados del juego versionados."
fi
echo "[6/7] Comprobaciones completadas."
echo "[7/7] WAA + Nx2Arm verificado; sin Peanuts Native."
echo "NOTA: la compilación integra el motor; Mario Kart 8 Deluxe y Sparking! ZERO siguen sujetos a pruebas reales en el teléfono."
