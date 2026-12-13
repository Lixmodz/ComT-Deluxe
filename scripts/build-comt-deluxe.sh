#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENGINE="${DROIDPLAY_DIR:-$ROOT/vendor/droidplay-core}"
INPUT="${1:-}"
OUT="${2:-$ROOT/build}"
PATCHER="$ROOT/scripts/apply-comt-branding.py"

fail() { echo "ERROR: $*" >&2; exit 1; }
[[ -e "$INPUT" ]] || fail "Uso: $0 <carpeta-NSP-XCI|carpeta-dump|archivo.nup> [salida]"
[[ -f "$ENGINE/scripts/build_android_from_nsp.py" ]] || fail "Inicializa DroidPlay Core: git submodule update --init --recursive"
[[ -f "$PATCHER" ]] || fail "Falta el parche de marca ComT-Deluxe."
command -v python3 >/dev/null || fail "Se necesita Python 3."
command -v keytool >/dev/null || fail "Se necesita JDK/keytool."

# Patch only the local build checkout. Restore upstream files even if compilation fails.
TMP="$(mktemp -d)"
FILES=(
  "dm/android/java/org/nxnative/android/GameStart.java"
  "dm/android/apk/AndroidManifest.game.xml"
  "dm/android/tools/build_apk.py"
)
restore_upstream() {
  for f in "${FILES[@]}"; do
    if [[ -f "$TMP/$f" ]]; then
      mkdir -p "$ENGINE/$(dirname "$f")"
      cp "$TMP/$f" "$ENGINE/$f"
    fi
  done
  rm -rf "$TMP"
}
for f in "${FILES[@]}"; do
  [[ -f "$ENGINE/$f" ]] || fail "Falta archivo upstream: $f"
  mkdir -p "$TMP/$(dirname "$f")"
  cp "$ENGINE/$f" "$TMP/$f"
done
trap restore_upstream EXIT INT TERM

echo "[1/4] Aplicando interfaz ComT-Deluxe al inicio del APK individual..."
python3 "$PATCHER" "$ENGINE"

echo "[2/4] Comprobando dependencias del constructor..."
python3 "$ENGINE/scripts/build_android_from_nsp.py" --check

KEY_ARGS=()
if [[ -n "${PROD_KEYS:-}" ]]; then
  [[ -f "$PROD_KEYS" ]] || fail "PROD_KEYS no apunta a un archivo existente."
  KEY_ARGS=(-k "$PROD_KEYS")
fi

mkdir -p "$OUT"
echo "[3/4] Preparando el título y compilando el motor nativo para Android..."
echo "Los archivos privados del juego y las claves permanecen en este equipo."
python3 "$ENGINE/scripts/build_android_from_nsp.py" "$INPUT" "${KEY_ARGS[@]}" \
  --game-apk --romfs-beside --out "$OUT" --progress json

echo "[4/4] Compilación terminada. Revisa el APK y el archivo .romfs generado."
echo "La pantalla inicial ComT-Deluxe será vertical; el juego se ejecutará en horizontal."
