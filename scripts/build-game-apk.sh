#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DROIDPLAY_DIR="${DROIDPLAY_DIR:-$ROOT/vendor/droidplay-core}"
GAME_INPUT="${1:-}"
OUT_DIR="${2:-$ROOT/build}"

if [[ -z "$GAME_INPUT" ]]; then
  echo "Uso: $0 <carpeta-NSP-XCI|carpeta-dump|archivo.nup> [carpeta-salida]" >&2
  echo "Esta compilación es exclusiva de Super Mario Odyssey." >&2
  echo "Para NSP/XCI: exporta PROD_KEYS=/ruta/a/tu/prod.keys" >&2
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

# El ID y la actualización objetivo se toman de la configuración del proyecto.
readarray -t GAME_TARGETS < <(python3 - "$ROOT/config/game.json" <<'PY'
import json, sys
from pathlib import Path
cfg = json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
game = cfg["game"]
supported = cfg["supported_games"]
expected_id = "0100000000010000"
expected_update = "1.4.1"
expected_build = 393216
if game.get("name") != "Super Mario Odyssey" or game.get("title_id") != expected_id:
    raise SystemExit("La configuración no está dedicada a Super Mario Odyssey.")
if game.get("target_update") != expected_update or game.get("target_update_version") != expected_build:
    raise SystemExit("La versión objetivo debe ser Super Mario Odyssey 1.4.1 (v393216).")
if len(supported) != 1 or supported[0].get("title_id") != expected_id:
    raise SystemExit("ComT Deluxe debe registrar únicamente Super Mario Odyssey.")
if supported[0].get("target_update") != expected_update or supported[0].get("target_update_version") != expected_build:
    raise SystemExit("El perfil de juego y la configuración principal no coinciden.")
print(expected_id)
print(expected_update)
PY
)
TARGET_TITLE_ID="${GAME_TARGETS[0]}"
TARGET_UPDATE="${GAME_TARGETS[1]}"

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

echo "Verificando que el contenido corresponda a Super Mario Odyssey..."
INFO_JSON="$(python3 "$BUILDER" "$GAME_INPUT" "${KEY_ARGS[@]}" --title-id "$TARGET_TITLE_ID" --info)"
printf '%s\n' "$INFO_JSON" > "$OUT_DIR/game-info.json"

python3 - "$OUT_DIR/game-info.json" "$TARGET_TITLE_ID" "$TARGET_UPDATE" <<'PY'
import json, sys
info = json.load(open(sys.argv[1], encoding="utf-8"))
expected_id = sys.argv[2].upper()
expected_update = sys.argv[3]
actual_id = str(info.get("title_id", "")).upper()
if actual_id != expected_id:
    raise SystemExit(f"Contenido incorrecto: se detectó {actual_id or 'un Title ID vacío'}, se esperaba {expected_id} (Super Mario Odyssey).")
if not info.get("profile") or info.get("name") != "Super Mario Odyssey":
    raise SystemExit("DroidPlay Core no cargó el perfil registrado de Super Mario Odyssey.")
versions = info.get("versions", [])
if expected_update not in versions:
    found = ", ".join(versions) or "ninguna"
    raise SystemExit(f"Falta la actualización requerida {expected_update}; versiones detectadas: {found}. No se iniciará el empaquetado.")
print(f"Reconocido correctamente: {info['name']} ({actual_id}).")
print(f"Actualización requerida {expected_update} detectada; se empaquetará esa versión explícitamente.")
PY

echo "Preparando Super Mario Odyssey 1.4.1 como aplicación individual..."
echo "Se fuerza el Title ID 0100000000010000 y la versión 1.4.1."
echo "El motor original de DroidPlay Core se conserva sin modificaciones."
echo "El RomFS se empaqueta como OBB dentro del XAPK para que GameStart lo encuentre automáticamente al iniciar."
python3 "$BUILDER" "$GAME_INPUT" "${KEY_ARGS[@]}" --title-id "$TARGET_TITLE_ID" --package "$TARGET_UPDATE" --game-apk --xapk --out "$OUT_DIR" --progress json

echo "Empaquetado terminado. Revisa el paquete .xapk en: $OUT_DIR"
