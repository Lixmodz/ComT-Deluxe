#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CORE="$ROOT/vendor/droidplay-core"
BUILDER="$CORE/scripts/build_android_from_nsp.py"

fail() { echo "ERROR: $*" >&2; exit 1; }

[[ "$(uname -s)" == "Linux" ]] || fail "Este setup requiere Linux x86_64."
[[ "$(uname -m)" == "x86_64" ]] || fail "El builder documenta soporte de setup para Linux x86_64."
command -v python3 >/dev/null 2>&1 || fail "Instala Python 3 antes de continuar."
[[ -f "$BUILDER" ]] || fail "Falta DroidPlay Core. Ejecuta git submodule update --init --recursive."

if [[ ! -x "$ROOT/.venv/bin/python" ]]; then
  python3 -m venv "$ROOT/.venv"
fi
PY="$ROOT/.venv/bin/python"

echo "Instalando los módulos Python requeridos en .venv..."
"$PY" -m pip install --upgrade pip
"$PY" -m pip install lz4 capstone fonttools zbic PySide6 backports.zstd

echo "Ejecutando el setup oficial de DroidPlay Core..."
echo "El instalador puede solicitar que aceptes la licencia del Android SDK."
"$PY" "$BUILDER" --setup

echo "Comprobando el entorno completo..."
"$PY" "$BUILDER" --check > "$ROOT/build-dependency-check.json"
"$PY" - "$ROOT/build-dependency-check.json" <<'PY'
import json, sys
rows = json.load(open(sys.argv[1], encoding="utf-8"))
missing = [r for r in rows if not r.get("ok")]
if missing:
    for r in missing:
        print(f"MISSING: {r['name']} — {r['detail']}")
    raise SystemExit("El entorno aún tiene requisitos pendientes.")
for r in rows:
    print(f"OK: {r['name']} — {r['detail']}")
PY

echo
echo "Entorno preparado. Para compilar:"
echo "./scripts/build-game-apk.sh \"RUTA_A_TU_ENTRADA_LOCAL\" ./build"
