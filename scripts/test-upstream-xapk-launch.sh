#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CORE="$ROOT/vendor/droidplay-core"
GAME_START="$CORE/dm/android/java/org/nxnative/android/GameStart.java"
BUILDER="$CORE/scripts/build_android_from_nsp.py"
MANIFEST="$CORE/dm/android/apk/AndroidManifest.game.xml"
APK_BUILDER="$CORE/dm/android/tools/build_apk.py"

for file in "$GAME_START" "$BUILDER" "$MANIFEST" "$APK_BUILDER"; do
  if [[ ! -f "$file" ]]; then
    echo "No se encontró el archivo upstream requerido: $file" >&2
    exit 1
  fi
done

python3 - "$GAME_START" "$BUILDER" "$MANIFEST" "$APK_BUILDER" <<'PY'
import sys
from pathlib import Path

start = Path(sys.argv[1]).read_text(encoding="utf-8")
builder = Path(sys.argv[2]).read_text(encoding="utf-8")
manifest = Path(sys.argv[3]).read_text(encoding="utf-8")
apk_builder = Path(sys.argv[4]).read_text(encoding="utf-8")
start_method = start.split("void start(int fd, long off, long len) throws Exception {", 1)[1].split("\n    }", 1)[0]
romfs_method = start.split("void romfs() {", 1)[1].split("\n    }", 1)[0]

checks = {
    "GameStart busca carpetas OBB de Android": "getObbDirs()" in start,
    "GameStart construye el nombre OBB con versionCode y packageName":
        '"main." + getPackageManager().getPackageInfo(getPackageName(), 0).getLongVersionCode() + "." + getPackageName() + ".obb"' in start,
    "GameStart abre el OBB en modo lectura":
        "ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)" in start,
    "GameStart valida y entrega DM_ROMFS":
        '"DMROMFS1"' in start and 'Os.setenv("DM_ROMFS", "fd:" + fd + ":" + off + ":" + len, true)' in start,
    "GameStart configura DM_ROMFS antes de abrir GameActivity":
        'Os.setenv("DM_ROMFS", "fd:" + fd + ":" + off + ":" + len, true)' in start_method
        and start_method.index('Os.setenv("DM_ROMFS"') < start_method.index("startActivity("),
    "GameStart inicia GameActivity automáticamente y cierra la pantalla inicial":
        "startActivity(new Intent(this, org.nxnative.android.GameActivity.class))" in start_method
        and "finish();" in start_method,
    "GameStart intenta leer el OBB antes de mostrar el selector manual":
        romfs_method.index("getObbDirs()") < romfs_method.index("choose.setVisibility(View.VISIBLE)")
        and "ParcelFileDescriptor.MODE_READ_ONLY" in romfs_method,
    "GameStart conserva selector manual como alternativa":
        "choose.setVisibility(View.VISIBLE)" in start and "Choose the game data" in start,
    "empaquetador crea OBB Android/obb/.../main.1":
        "obb = f'Android/obb/{pkg}/main.1.{pkg}.obb'" in builder,
    "manifiesto XAPK declara version_code 1":
        "'version_code': '1'" in builder,
    "manifiesto XAPK enlaza la expansion OBB":
        "'expansions': [{'file': obb, 'install_location': 'EXTERNAL_STORAGE', 'install_path': obb}]" in builder,
    "XAPK incluye manifest, APK y OBB":
        "z.writestr('manifest.json'" in builder and "z.write(apk, f'{pkg}.apk')" in builder and "z.open(zipfile.ZipInfo(obb" in builder,
    "OBB contiene primero RomFS":
        "put(rom)" in builder,
    "AndroidManifest.game.xml declara versionCode 1":
        'android:versionCode="1"' in manifest,
    "build_apk usa AndroidManifest.game.xml":
        "AndroidManifest.game.xml" in apk_builder,
    "paquete de la app deriva del Title ID":
        "org.nxnative.game.t" in apk_builder and "title_id.lower()" in apk_builder,
}

failed = [label for label, ok in checks.items() if not ok]
for label, ok in checks.items():
    print(("OK: " if ok else "ERROR: ") + label)
if failed:
    raise SystemExit("Contrato XAPK/autoarranque upstream cambió: " + "; ".join(failed))
print("OK: el XAPK coincide con la ruta OBB y GameStart configura DM_ROMFS e inicia GameActivity automáticamente.")
PY
