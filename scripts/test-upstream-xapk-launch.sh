#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GAME_START="$ROOT/vendor/droidplay-core/dm/android/java/org/nxnative/android/GameStart.java"

if [[ ! -f "$GAME_START" ]]; then
  echo "No se encontró GameStart.java del submódulo fijado." >&2
  exit 1
fi

python3 - "$GAME_START" <<'PY'
import sys
from pathlib import Path

src = Path(sys.argv[1]).read_text(encoding="utf-8")
checks = {
    "busca carpetas OBB de Android": "getObbDirs()" in src,
    "construye el nombre OBB con versionCode y packageName": '"main." + getPackageManager().getPackageInfo(getPackageName(), 0).getLongVersionCode() + "." + getPackageName() + ".obb"' in src,
    "abre el OBB en modo lectura": "ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)" in src,
    "valida los datos antes de arrancar": '"DMROMFS1"' in src and "dataBytes > 0 && size != dataBytes" in src,
    "entrega el descriptor RomFS al motor": 'Os.setenv("DM_ROMFS", "fd:" + fd + ":" + off + ":" + len, true)' in src,
    "continúa a GameActivity": "new Intent(this, org.nxnative.android.GameActivity.class)" in src,
    "mantiene selector manual solo como alternativa": 'choose.setVisibility(View.VISIBLE)' in src and "Choose the game data" in src,
}
failed = [label for label, ok in checks.items() if not ok]
for label, ok in checks.items():
    print(("OK: " if ok else "ERROR: ") + label)
if failed:
    raise SystemExit("El flujo XAPK/autoarranque upstream cambió: " + "; ".join(failed))
print("OK: el GameStart fijado conserva la detección automática del OBB y el arranque del juego.")
PY
