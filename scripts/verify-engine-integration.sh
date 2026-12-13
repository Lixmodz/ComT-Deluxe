#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENGINE="$ROOT/vendor/droidplay-core"
TITLE_ID="0100152000022000"

fail() {
  echo "ERROR: $*" >&2
  exit 1
}

echo "[1/5] Comprobando submódulo DroidPlay Core..."
[[ -f "$ENGINE/.git" || -d "$ENGINE/.git" ]] || fail "Submódulo no inicializado. Ejecuta: git submodule update --init --recursive"
[[ -f "$ENGINE/scripts/build_android_from_nsp.py" ]] || fail "Falta el constructor Android upstream."
[[ -f "$ENGINE/dm/android/tools/build_apk.py" ]] || fail "Falta el empaquetador APK upstream."

echo "[2/5] Comprobando perfil dedicado de Mario Kart 8 Deluxe..."
PROFILE="$ENGINE/dm/games/$TITLE_ID"
[[ -d "$PROFILE" ]] || fail "No existe el perfil $TITLE_ID."
[[ -f "$PROFILE/README.md" ]] || fail "El perfil no contiene README.md."
grep -Rqs "$TITLE_ID" "$PROFILE" || fail "El perfil no parece corresponder al Title ID esperado."

echo "[3/5] Comprobando contrato de aplicación individual..."
grep -q -- "--game-apk" "$ENGINE/dm/android/tools/build_apk.py" || fail "El empaquetador no declara --game-apk."
grep -q -- "--romfs-beside" "$ENGINE/scripts/build_android_from_nsp.py" || fail "El constructor no declara --romfs-beside."

echo "[4/5] Comprobando wrapper local..."
bash -n "$ROOT/scripts/build-game-apk.sh" || fail "El wrapper tiene errores de sintaxis."
grep -q 'build_android_from_nsp.py' "$ROOT/scripts/build-game-apk.sh" || fail "El wrapper no llama al constructor upstream."

echo "[5/5] Comprobando que los datos privados no se incluyan por accidente..."
if git -C "$ROOT" ls-files | grep -E '(^|/)(prod\\.keys|.*\\.(nsp|xci|nup|romfs))$' >/dev/null; then
  fail "Se detectaron claves o archivos del juego versionados. Retíralos del repositorio."
fi

echo "OK: submódulo, perfil, empaquetador y wrapper verificados."
echo "NOTA: esta verificación no compila el juego ni demuestra que el APK funcione en un dispositivo."
