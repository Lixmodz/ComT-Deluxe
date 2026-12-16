#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CORE="$ROOT/vendor/droidplay-core"
GAME_START="$CORE/dm/android/java/org/nxnative/android/GameStart.java"
BUILDER="$CORE/scripts/build_android_from_nsp.py"

for file in "$GAME_START" "$BUILDER"; do
  if [[ ! -f "$file" ]]; then
    echo "No se encontró el archivo upstream requerido: $file" >&2
    exit 1
  fi
done

python3 - "$GAME_START" "$BUILDER" <<'PY'
import sys
from pathlib import Path

start = Path(sys.argv[1]).read_text(encoding="utf-8")
builder = Path(sys.argv[2]).read_text(encoding="utf-8")

checks = {
    "GameStart busca carpetas OBB de Android": "getObbDirs()" in start,
    "GameStart construye el nombre OBB con versionCode y packageName":
        '"main." + getPackageManager().getPackageInfo(getPackageName(), 0).getLongVersionCode() + "." + getPackageName() + ".obb"' in start,
    "GameStart abre el OBB en modo lectura":
        "ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)" in start,
    "GameStart valida los datos antes de arrancar":
        '"DMROMFS1"' in start and "dataBytes > 0 && size != dataBytes" in start,
    "GameStart entrega el descriptor RomFS al motor":
        'Os.setenv("DM_ROMFS", "fd:" + fd + ":" + off + ":" + len, true)' in start,
    "GameStart continúa a GameActivity":
        "new Intent(this, org.nxnative.android.GameActivity.class)" in start,
    "GameStart conserva selector manual solo como alternativa":
        "choose.setVisibility(View.VISIBLE)" in start and "Choose the game data" in start,

    "empaquetador genera OBB en Android/obb con main.1":
        "obb = f'Android/obb/{pkg}/main.1.{pkg}.obb'" in builder,
    "manifiesto XAPK declara version_code 1":
        "'version_code': '1'" in builder,
    "manifiesto usa el mismo archivo OBB como expansion":
        "'expansions': [{'file': obb, 'install_location': 'EXTERNAL_STORAGE', 'install_path': obb}]" in builder,
    "XAPK incluye manifiesto, APK y OBB":
        "z.writestr('manifest.json'" in builder and "z.write(apk, f'{pkg}.apk')" in builder and "z.open(zipfile.ZipInfo(obb" in builder,
    "OBB contiene primero RomFS":
        "put(rom)" in builder,
}

failed = [label for label, ok in checks.items() if not ok]
for label, ok in checks.items():
    print(("OK: " if ok else "ERROR: ") + label)
if failed:
    raise SystemExit("Contrato XAPK/autoarranque upstream cambió: " + "; ".join(failed))
print("OK: el empaquetador y GameStart coinciden en nombre, versión y ruta del OBB.")
PY
