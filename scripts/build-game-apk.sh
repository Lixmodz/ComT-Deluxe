#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DROIDPLAY_DIR="${DROIDPLAY_DIR:-$ROOT/vendor/droidplay-core}"
PYTHON="${PYTHON:-$([[ -x "$ROOT/.venv/bin/python" ]] && echo "$ROOT/.venv/bin/python" || command -v python3)}"
GAME_INPUT="${1:-}"
OUT_DIR="${2:-$ROOT/build}"
GAME_TITLE_ID="010035F022078000"
GAME_NAME="DRAGON BALL: Sparking! ZERO"
TARGET_PACKAGE="v327680"
GAME_PROFILE="$DROIDPLAY_DIR/dm/games/$GAME_TITLE_ID"

fail() { echo "ERROR: $*" >&2; exit 1; }

if [[ -z "$GAME_INPUT" ]]; then
  echo "Uso: $0 <entrada-local-del-juego> [carpeta-salida]" >&2
  exit 2
fi
[[ -e "$GAME_INPUT" ]] || fail "No existe la entrada del juego: $GAME_INPUT"
[[ -x "$PYTHON" ]] || fail "No se encontró Python 3. Activa .venv o define PYTHON."

BUILDER="$DROIDPLAY_DIR/scripts/build_android_from_nsp.py"
[[ -f "$BUILDER" ]] || fail "No se encuentra DroidPlay Core. Ejecuta: git submodule update --init --recursive"
[[ -f "$GAME_PROFILE/README.md" && -f "$GAME_PROFILE/game.tsv" && -f "$GAME_PROFILE/shader_map.tsv" ]] || fail "Falta el perfil completo de $GAME_NAME ($GAME_TITLE_ID)."

KEY_ARGS=()
if [[ -n "${PROD_KEYS:-}" ]]; then
  [[ -f "$PROD_KEYS" ]] || fail "PROD_KEYS apunta a un archivo inexistente."
  KEY_ARGS=(-k "$PROD_KEYS")
fi

mkdir -p "$OUT_DIR"
echo "Comprobando dependencias de DroidPlay Core..."
CHECK_JSON="$("$PYTHON" "$BUILDER" --check)"
printf '%s\n' "$CHECK_JSON" > "$OUT_DIR/dependency-check.json"

"$PYTHON" - "$OUT_DIR/dependency-check.json" <<'PY'
import json, sys
rows = json.load(open(sys.argv[1], encoding="utf-8"))
missing = [row for row in rows if not row.get("ok")]
if missing:
    print("Faltan requisitos para compilar:")
    for row in missing:
        print(f"- {row['name']}: {row['detail']}. {row.get('fix', '')}")
    print("Ejecuta primero: bash scripts/setup-build-env.sh")
    sys.exit(1)
print("Todos los requisitos de compilación están disponibles.")
PY

echo "Comprobando identidad y versión de la entrada..."
INFO_JSON="$("$PYTHON" "$BUILDER" "$GAME_INPUT" "${KEY_ARGS[@]}" --info)"
printf '%s\n' "$INFO_JSON" > "$OUT_DIR/game-info.json"
"$PYTHON" - "$OUT_DIR/game-info.json" "$GAME_TITLE_ID" "$TARGET_PACKAGE" "$GAME_NAME" <<'PY'
import json, sys
info = json.load(open(sys.argv[1], encoding="utf-8"))
expected_id, expected_version, expected_name = sys.argv[2:]
actual_id = str(info.get("title_id", "")).upper()
versions = [str(v) for v in info.get("versions", [])]
actual_name = info.get("name", "")
if actual_id != expected_id:
    raise SystemExit(f"Title ID incorrecto: se esperaba {expected_id}, se detectó {actual_id or 'desconocido'}. No se compilará.")
if expected_version not in versions:
    raise SystemExit(f"No se encontró la versión objetivo {expected_version}. Versiones detectadas: {', '.join(versions) or 'ninguna'}.")
if actual_name and actual_name.casefold() != expected_name.casefold():
    raise SystemExit(f"El perfil detectado se llama '{actual_name}', no '{expected_name}'.")
if not info.get("profile") or info.get("provisional", False):
    raise SystemExit("El builder no encontró un perfil oficial no provisional para este Title ID. Se cancela la compilación.")
print(f"Entrada confirmada: {actual_name or expected_name} / {actual_id} / {expected_version}")
PY

echo "Empaquetando $GAME_NAME ($GAME_TITLE_ID), versión $TARGET_PACKAGE..."
echo "La APK individual y el RomFS externo se generarán en: $OUT_DIR"
"$PYTHON" "$BUILDER" "$GAME_INPUT" "${KEY_ARGS[@]}" --package "$TARGET_PACKAGE" --game-apk --romfs-beside --out "$OUT_DIR" --progress json

echo "Empaquetado terminado. Comprueba el APK y el archivo .romfs en: $OUT_DIR"
