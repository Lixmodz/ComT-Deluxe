#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
NX2ARM="$ROOT/vendor/nx2arm"
TITLE_ID="0100152000022000"
PROFILE="$NX2ARM/nxnative/dm/games/$TITLE_ID"
CANDIDATE="$ROOT/app/src/main/assets/profiles/mario-kart-8-deluxe/android.tsv"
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
grep -q '^status[[:space:]]\+experimental$' "$CANDIDATE" || fail "El perfil externo debe permanecer marcado experimental."
grep -q '^package[[:space:]]\+org.nx2a.t0100152000022000$' "$CANDIDATE" || fail "Paquete candidato incorrecto."

echo "[3/6] Comprobando la integración real de Peanuts Native..."
[[ -f "$ROOT/peanuts-runtime/build.gradle.kts" ]] || fail "Falta el módulo aislado peanuts-runtime."
grep -q 'include(":app", ":peanuts-runtime")' "$ROOT/settings.gradle.kts" || fail "Gradle no incluye el runtime Peanuts Native."
grep -q 'implementation(project(":peanuts-runtime"))' "$ROOT/app/build.gradle.kts" || fail "WAA no enlaza el runtime Peanuts Native."
grep -q 'id("com.android.library") version "9.4.1" apply false' "$ROOT/vendor/nx2arm/android/settings.gradle.kts" || fail "El Gradle raíz de Nx2Arm no registra el plugin Android Library."
grep -q 'include(":peanuts-runtime")' "$ROOT/vendor/nx2arm/android/settings.gradle.kts" || fail "El Gradle raíz de Nx2Arm no incluye el módulo Peanuts Native."
grep -q 'project(":peanuts-runtime").projectDir' "$ROOT/vendor/nx2arm/android/settings.gradle.kts" || fail "El Gradle raíz no apunta al módulo Peanuts Native de WAA."
grep -q 'src/ondevice/java' "$ROOT/peanuts-runtime/build.gradle.kts" || fail "Falta el servicio de empaquetado on-device."
grep -q 'NX_PACK_ENGINE", quoted("native")' "$ROOT/peanuts-runtime/build.gradle.kts" || fail "El motor de empaquetado no es el nativo."
grep -q 'packPython' "$ROOT/peanuts-runtime/build.gradle.kts" || fail "No se empaqueta CPython para el teléfono."
grep -q 'packTools' "$ROOT/peanuts-runtime/build.gradle.kts" || fail "No se empaquetan las herramientas de preparación."
grep -q 'BuildPipeline.start(' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "WAA no llama al BuildPipeline de Peanuts Native."
grep -q 'BuildPipeline.resume(this)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "WAA no reanuda trabajos pendientes."
grep -q 'AppStorage.pack(this, MARIO_KART_TITLE_ID)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "WAA no recupera el pack generado por Peanuts Native."
grep -q 'PeanutsGameActivity::class.java' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "WAA no inicia el host nativo de Peanuts Native."
grep -q 'PeanutsNativeArtifactValidator.validate' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "WAA no valida el pack antes de abrirlo."
grep -q 'launchSavedMarioKart' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "Falta el inicio manual del juego."
grep -q 'INICIAR JUEGO' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "La UI no ofrece inicio manual tras un cierre."
if grep -q 'window.decorView.post { launchMarioKart' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt"; then fail "El launcher todavía inicia automáticamente el juego al recrearse."; fi
[[ -f "$ROOT/peanuts-runtime/src/main/java/dev/nxnative/android/WaaPeanutsExitBridge.java" ]] || fail "Falta el puente de diagnóstico de salida."
grep -q 'ExitWatch.end(context' "$ROOT/peanuts-runtime/src/main/java/dev/nxnative/android/WaaPeanutsExitBridge.java" || fail "El puente no consulta el resultado real de ExitWatch."
grep -q 'ExitWatch.shown(context)' "$ROOT/peanuts-runtime/src/main/java/dev/nxnative/android/WaaPeanutsExitBridge.java" || fail "El aviso de salida no se marca como mostrado."
grep -q 'WaaPeanutsExitBridge.pending(this)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "WAA no consulta el diagnóstico de salida."
grep -q 'android:process=":game"' "$ROOT/peanuts-runtime/src/main/AndroidManifest.xml" || fail "El proceso del juego no coincide con el ExitWatch de Peanuts Native."
if grep -q 'android:process=":peanuts_game"' "$ROOT/peanuts-runtime/src/main/AndroidManifest.xml"; then fail "Quedó un nombre de proceso incompatible con ExitWatch."; fi
grep -q 'WaaPeanutsGameBridge.gamePath' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "WAA no resuelve la ruta del dump importado."
grep -q 'WaaPeanutsResourcesBridge.openDriver' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "WAA no abre el gestor de drivers de Peanuts Native."
grep -q 'WaaPeanutsSettingsBridge.fpsCap' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "WAA no conecta los ajustes de FPS."
if grep -q 'ESCALADO GRÁFICO' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt"; then fail "La UI todavía expone el escalado gráfico."; fi
grep -q 'WaaPeanutsResourcesBridge.openKeys' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "WAA no abre el importador de Keys de Peanuts Native."
grep -q 'WaaPeanutsResourcesBridge.openFirmware' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "WAA no abre el importador de firmware de Peanuts Native."
grep -q 'PeanutsPrefs.hasKeys' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "WAA no valida las Keys antes de importar NSP/XCI."
grep -q 'LinearProgressIndicator' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "WAA no muestra el progreso de preparación."
grep -q 'build_started_at' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "WAA no conserva el tiempo transcurrido de preparación."
grep -q 'android:name=".PackService"' "$ROOT/peanuts-runtime/src/main/AndroidManifest.xml" || fail "Falta PackService."
grep -q 'dev.peanuts.build.BuildService' "$ROOT/peanuts-runtime/src/main/AndroidManifest.xml" || fail "Falta BuildService."
grep -q 'libnxadreno.so' "$ROOT/.github/workflows/android-apk.yml" || fail "No se construye el loader de drivers Vulkan."
grep -q 'libnximport.so' "$ROOT/.github/workflows/android-apk.yml" || fail "No se construye el importador nativo."
grep -q 'libnxhost_0100152000022000.so' "$ROOT/.github/workflows/android-apk.yml" || fail "No se construye el host ARM64 de Mario Kart."
echo "OK: WAA llama al pipeline real de Peanuts Native y valida el resultado antes del inicio."

echo "[4/6] Comprobando el lector de perfil..."
grep -q 'MarioKartProfile.load(context)' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MainActivity.kt" || fail "La UI no carga el perfil."
grep -q 'profiles/mario-kart-8-deluxe/android.tsv' "$ROOT/app/src/main/java/com/lixmodz/comtdeluxe/MarioKartProfile.kt" || fail "El lector apunta a otro asset."

echo "[5/6] Comprobando seguridad del repositorio..."
if git -C "$ROOT" ls-files | grep -E '(^|/)(prod\.keys|.*\.(nsp|xci|nsz|xcz|nup|romfs))$' >/dev/null; then
  fail "Se detectaron archivos privados del juego versionados."
fi
echo "[6/6] Comprobaciones completadas."
echo "NOTA: la compilación integra el motor; la compatibilidad final de Mario Kart 8 Deluxe aún requiere prueba en el teléfono."
