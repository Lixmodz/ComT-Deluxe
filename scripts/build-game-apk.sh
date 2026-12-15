#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DROIDPLAY_DIR="${DROIDPLAY_DIR:-$ROOT/vendor/droidplay-core}"
GAME_INPUT="${1:-}"
OUT_DIR="${2:-$ROOT/build}"
GAME_TITLE_ID="010035F022078000"
GAME_NAME="DRAGON BALL: Sparking! ZERO"
GAME_PROFILE="$DROIDPLAY_DIR/dm/games/$GAME_TITLE_ID"

if [[ -z "$GAME_INPUT" ]]; then
  echo "Uso: $0 <entrada-local-del-juego> [carpeta-salida]" >&2
  exit 2
fi

if [[ ! -e "$GAME_INPUT" ]]; then
  echo "No existe la entrada del juego: $GAME_INPUT" >&2
  exit 2
fi

BUILDER="$DROIDPLAY_DIR/scripts/build_android_from_nsp.py"
if [[ ! -f "$BUILDER" ]]; then
  echo "No se encuentra DroidPlay Core. Ejecuta: git submodule update --init --recursive" >&2
  exit 2
fi

if [[ ! -f "$GAME_PROFILE/README.md" || ! -f "$GAME_PROFILE/game.tsv" ]]; then
  echo "No se encuentra el perfil de $GAME_NAME ($GAME_TITLE_ID)." >&2
  echo "Comprueba el submódulo DroidPlay Core fijado en v0.8.14." >&2
  exit 2
fi

KEY_ARGS=()
if [[ -n "${PROD_KEYS:-}" ]]; then
  if [[ ! -f "$PROD_KEYS" ]]; then
    echo "PROD_KEYS apunta a un archivo inexistente." >&2
    exit 2
  fi
  KEY_ARGS=(-k "$PROD_KEYS")
fi

mkdir -p "$OUT_DIR"
echo "Comprobando dependencias de DroidPlay Core..."
CHECK_JSON="$(python3 "$BUILDER" --check)"
printf '%s\n' "$CHECK_JSON" > "$OUT_DIR/dependency-check.json"

python3 - "$OUT_DIR/dependency-check.json" <<'PY'
import json, sys
rows = json.load(open(sys.argv[1], encoding="utf-8"))
missing = [row for row in rows if not row.get("ok")]
if missing:
    print("Faltan requisitos para compilar:")
    for row in missing:
        print(f"- {row['name']}: {row['detail']}. {row.get('fix', '')}")
    sys.exit(1)
print("Todos los requisitos de compilación están disponibles.")
PY

echo "Preparando $GAME_NAME ($GAME_TITLE_ID)..."
echo "El builder upstream debe reconocer el Title ID de la entrada y aplicar su perfil."
echo "El RomFS se deja junto al APK para mantener pequeño el instalador."
python3 "$BUILDER" "$GAME_INPUT" "${KEY_ARGS[@]}" --game-apk --romfs-beside --out "$OUT_DIR" --progress json

echo "Empaquetado terminado. Revisa el APK y el archivo .romfs en: $OUT_DIR"
