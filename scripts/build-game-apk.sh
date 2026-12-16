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

# El empaquetador --xapk solo crea el paquete: no lo instala ni lo abre.
# Si hay un único Android conectado por ADB, desplegamos APK + OBB y abrimos
# la actividad de entrada original de DroidPlay. Sin dispositivo, conservamos
# el XAPK para instalación manual; nunca tocamos el motor upstream.
python3 - "$OUT_DIR" "${ADB_SERIAL:-}" <<'PY'
import json, os, shutil, subprocess, sys, tempfile, zipfile
from pathlib import Path

out_dir = Path(sys.argv[1])
requested_serial = sys.argv[2].strip()
packages = sorted(out_dir.glob("*.xapk"), key=lambda p: p.stat().st_mtime, reverse=True)
if not packages:
    raise SystemExit("ERROR: terminó el proceso, pero no se encontró ningún XAPK para instalar.")

adb = shutil.which("adb")
if not adb:
    print("No se instaló automáticamente: ADB no está disponible. El XAPK quedó listo para instalar manualmente.")
    raise SystemExit(0)

devices = subprocess.run([adb, "devices"], check=True, capture_output=True, text=True).stdout
connected = [line.split()[0] for line in devices.splitlines()[1:] if len(line.split()) >= 2 and line.split()[1] == "device"]
if requested_serial:
    if requested_serial not in connected:
        raise SystemExit(f"ADB_SERIAL={requested_serial} no está conectado o no autorizó la depuración.")
    serial = requested_serial
elif len(connected) == 1:
    serial = connected[0]
elif not connected:
    print("XAPK listo. Conecta y autoriza el Android por USB/ADB para instalarlo y abrir Odyssey automáticamente.")
    raise SystemExit(0)
else:
    print("Hay varios Android conectados. Define ADB_SERIAL con el número del dispositivo; el XAPK quedó listo.")
    raise SystemExit(0)

xapk = packages[0]
with zipfile.ZipFile(xapk) as z:
    manifest = json.loads(z.read("manifest.json"))
    package = manifest["package_name"]
    apk_name = package + ".apk"
    obb_name = f"Android/obb/{package}/main.1.{package}.obb"
    names = set(z.namelist())
    if apk_name not in names or obb_name not in names:
        raise SystemExit("El XAPK no contiene el APK y el OBB esperados; no se instalará.")
    with tempfile.TemporaryDirectory(prefix="comt-odyssey-") as tmp:
        apk_path = Path(tmp) / apk_name
        obb_path = Path(tmp) / "main.1." + Path(package + ".obb")
        apk_path.write_bytes(z.read(apk_name))
        with z.open(obb_name) as src, open(obb_path, "wb") as dst:
            shutil.copyfileobj(src, dst, 16 << 20)
        def adb_run(*args):
            subprocess.run([adb, "-s", serial, *args], check=True)
        print(f"Instalando {manifest.get('name', 'Super Mario Odyssey')} en {serial}...")
        adb_run("install", "-r", str(apk_path))
        remote_dir = f"/sdcard/Android/obb/{package}"
        adb_run("shell", "mkdir", "-p", remote_dir)
        adb_run("push", str(obb_path), f"{remote_dir}/main.1.{package}.obb")
        print("Abriendo la actividad GameStart del motor original...")
        adb_run("shell", "monkey", "-p", package, "1")
print("Instalación completada y solicitud de inicio enviada. La primera apertura puede tardar mientras GameStart extrae los shaders.")
PY

echo "Proceso de preparación finalizado."
