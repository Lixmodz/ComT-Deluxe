#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

mkdir -p "$TMP/mock-core/scripts"
cat > "$TMP/mock-core/scripts/build_android_from_nsp.py" <<'PY'
#!/usr/bin/env python3
import json
import os
import sys
import zipfile

args = sys.argv[1:]
if args == ["--check"]:
    print(json.dumps([{"name": "mock dependency", "ok": True, "detail": "available"}]))
elif "--info" in args:
    title_id = os.environ.get("MOCK_TITLE_ID", "0100000000010000")
    names = {
        "0100000000010000": "Super Mario Odyssey",
        "0100152000022000": "Mario Kart 8 Deluxe",
    }
    versions = os.environ.get("MOCK_VERSIONS", "1.4.1").split(",")
    print(json.dumps({
        "title_id": title_id,
        "profile": True,
        "name": names.get(title_id, "Unknown"),
        "versions": versions,
    }))
else:
    with open(os.environ["MOCK_PACKAGE_LOG"], "w", encoding="utf-8") as f:
        f.write("\n".join(args))
    out = args[args.index("--out") + 1]
    os.makedirs(out, exist_ok=True)
    package = "org.nxnative.game.t0100000000010000"
    with zipfile.ZipFile(os.path.join(out, "Super Mario Odyssey.xapk"), "w") as z:
        z.writestr("manifest.json", json.dumps({"package_name": package, "name": "Super Mario Odyssey"}))
        z.writestr(package + ".apk", b"mock-apk")
        z.writestr(f"Android/obb/{package}/main.1.{package}.obb", b"DMROMFS1mock-romfs")
    print("mock package step")
PY
chmod +x "$TMP/mock-core/scripts/build_android_from_nsp.py"
mkdir -p "$TMP/game-input" "$TMP/bin"
cat > "$TMP/bin/adb" <<'ADB'
#!/usr/bin/env bash
if [[ "$1" == "devices" ]]; then
  printf 'List of devices attached\n'
  exit 0
fi
exit 1
ADB
chmod +x "$TMP/bin/adb"
export PATH="$TMP/bin:$PATH"

# Caso positivo: Odyssey 1.4.1 debe llegar al empaquetador con la versión fijada.
DROIDPLAY_DIR="$TMP/mock-core" \
MOCK_PACKAGE_LOG="$TMP/package-args.txt" \
  "$ROOT/scripts/build-game-apk.sh" "$TMP/game-input" "$TMP/out-ok" >"$TMP/positive.log"
grep -q "Reconocido correctamente: Super Mario Odyssey (0100000000010000)" "$TMP/positive.log"
grep -q "Actualización requerida 1.4.1 detectada" "$TMP/positive.log"
grep -q -- "--title-id" "$TMP/package-args.txt"
grep -q "0100000000010000" "$TMP/package-args.txt"
grep -q -- "--package" "$TMP/package-args.txt"
grep -q "1.4.1" "$TMP/package-args.txt"
grep -q -- "--game-apk" "$TMP/package-args.txt"
grep -q -- "--xapk" "$TMP/package-args.txt"
if grep -q -- "--romfs-beside" "$TMP/package-args.txt"; then
  echo "ERROR: se volvió a activar el selector manual de RomFS." >&2
  exit 1
fi

# Caso negativo: Mario Kart debe detenerse antes de empaquetar.
set +e
DROIDPLAY_DIR="$TMP/mock-core" \
MOCK_TITLE_ID="0100152000022000" \
MOCK_PACKAGE_LOG="$TMP/package-args-negative.txt" \
  "$ROOT/scripts/build-game-apk.sh" "$TMP/game-input" "$TMP/out-bad" >"$TMP/negative.log" 2>&1
status=$?
set -e
if [[ "$status" -eq 0 ]]; then
  echo "ERROR: se aceptó Mario Kart como si fuera Odyssey." >&2
  exit 1
fi
grep -q "Contenido incorrecto" "$TMP/negative.log"
if [[ -e "$TMP/package-args-negative.txt" ]]; then
  echo "ERROR: el empaquetado se ejecutó con un juego incorrecto." >&2
  exit 1
fi

# Caso negativo: Odyssey sin la actualización objetivo tampoco debe empaquetarse.
set +e
DROIDPLAY_DIR="$TMP/mock-core" \
MOCK_VERSIONS="1.0.0" \
MOCK_PACKAGE_LOG="$TMP/package-args-no-update.txt" \
  "$ROOT/scripts/build-game-apk.sh" "$TMP/game-input" "$TMP/out-no-update" >"$TMP/no-update.log" 2>&1
status=$?
set -e
if [[ "$status" -eq 0 ]]; then
  echo "ERROR: se aceptó Odyssey sin la actualización 1.4.1." >&2
  exit 1
fi
grep -q "Falta la actualización requerida 1.4.1" "$TMP/no-update.log"
if [[ -e "$TMP/package-args-no-update.txt" ]]; then
  echo "ERROR: se empaquetó Odyssey sin la actualización requerida." >&2
  exit 1
fi

echo "OK: Odyssey 1.4.1 se acepta; Mario Kart y Odyssey sin 1.4.1 se rechazan."
