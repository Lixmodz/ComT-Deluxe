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

# El ID se toma de la configuración de esta variante, no se deja a la
# detección ambigua de una carpeta que pudiera contener restos de otro juego.
TARGET_TITLE_ID="$(python3 - "$ROOT/config/game.json" <<'PY'
import json, sys
from pathlib import Path
cfg = json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
game = cfg["game"]
supported = cfg["supported_games"]
expected = "0100000000010000"
if game.get("name") != "Super Mario Odyssey" or game.get("title_id") != expected:
    raise SystemExit("La configuración no está dedicada a Super Mario Odyssey.")
if len(supported) != 1 or supported[0].get("title_id") != expected:
    raise SystemExit("ComT Deluxe debe registrar únicamente Super Mario Odyssey.")
print(expected)
PY
)"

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
INFO_JSON="$("$(
  command -v python3
)" "$BUILDER" "$GAME_INPUT" "${KEY_ARGS[@]}" --title-id "$TARGET_TITLE_ID" --info)"
printf '%s\n' "$INFO_JSON" > "$OUT_DIR/game-info.json"

python3 - "$OUT_DIR/game-info.json" "$TARGET_TITLE_ID" <<'PY'
import json, sys
info = json.load(open(sys.argv[1], encoding="utf-8"))
expected = sys.argv[2].upper()
actual = str(info.get("title_id", "")).upper()
if actual != expected:
    raise SystemExit(f"Contenido incorrecto: se detectó {actual or 'un Title ID vacío'}, se esperaba {expected} (Super Mario Odyssey).")
if not info.get("profile"):
    raise SystemExit("DroidPlay Core detectó el juego, pero no cargó su perfil registrado. Revisa el submódulo y la versión del motor.")
if info.get("name") != "Super Mario Odyssey":
    raise SystemExit(f"El perfil detectado no corresponde a Super Mario Odyssey: {info.get('name')!r}.")
print(f"Reconocido correctamente: {info['name']} ({actual}). Perfil registrado disponible.")
print("Versiones encontradas:", ", ".join(info.get("versions", [])) or "no indicadas")
PY

echo "Preparando Super Mario Odyssey como aplicación individual..."
echo "Se fuerza el Title ID 0100000000010000 para que el motor seleccione el perfil correcto."
echo "El motor original de DroidPlay Core se conserva sin modificaciones."
echo "El RomFS se deja junto al APK porque puede superar el tamaño máximo práctico de un APK."
python3 "$BUILDER" "$GAME_INPUT" "${KEY_ARGS[@]}" --title-id "$TARGET_TITLE_ID" --game-apk --romfs-beside --out "$OUT_DIR" --progress json

echo "Empaquetado terminado. Revisa el APK y el archivo .romfs en: $OUT_DIR"
