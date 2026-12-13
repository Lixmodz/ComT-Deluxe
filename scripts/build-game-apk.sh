#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DROIDPLAY_DIR="${DROIDPLAY_DIR:-$ROOT/vendor/droidplay-core}"
GAME_INPUT="${1:-}"
OUT_DIR="${2:-$ROOT/build}"

if [[ -z "$GAME_INPUT" ]]; then
  echo "Uso: PROD_KEYS=/ruta/prod.keys $0 <carpeta-del-juego|archivo.nup> [carpeta-salida]" >&2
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

if [[ -f "$GAME_INPUT" && "$GAME_INPUT" == *.nup ]]; then
  KEY_ARGS=()
else
  if [[ -z "${PROD_KEYS:-}" || ! -f "$PROD_KEYS" ]]; then
    echo "Para entradas NSP/XCI/carpeta necesitas definir PROD_KEYS con tu archivo local prod.keys." >&2
    exit 2
  fi
  KEY_ARGS=(-k "$PROD_KEYS")
fi

mkdir -p "$OUT_DIR"
echo "Comprobando dependencias de DroidPlay Core..."
python3 "$BUILDER" --check

echo "Iniciando empaquetado individual de Mario Kart 8 Deluxe..."
python3 "$BUILDER" "$GAME_INPUT" "${KEY_ARGS[@]}" --game-apk --out "$OUT_DIR" --progress json

echo "Proceso de empaquetado finalizado. Revisa los archivos generados en: $OUT_DIR"
