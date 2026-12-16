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

args = sys.argv[1:]
if args == ["--check"]:
    print(json.dumps([{"name": "mock dependency", "ok": True, "detail": "available"}]))
elif "--info" in args:
    title_id = os.environ.get("MOCK_TITLE_ID", "0100000000010000")
    names = {
        "0100000000010000": "Super Mario Odyssey",
        "0100152000022000": "Mario Kart 8 Deluxe",
    }
    print(json.dumps({
        "title_id": title_id,
        "profile": True,
        "name": names.get(title_id, "Unknown"),
        "versions": ["mock"],
    }))
else:
    with open(os.environ["MOCK_PACKAGE_LOG"], "w", encoding="utf-8") as f:
        f.write("\\n".join(args))
    print("mock package step")
PY
chmod +x "$TMP/mock-core/scripts/build_android_from_nsp.py"
mkdir -p "$TMP/game-input"

# Caso positivo: Odyssey debe llegar al paso de empaquetado con su Title ID.
DROIDPLAY_DIR="$TMP/mock-core" \
MOCK_PACKAGE_LOG="$TMP/package-args.txt" \
  "$ROOT/scripts/build-game-apk.sh" "$TMP/game-input" "$TMP/out-ok" >"$TMP/positive.log"
grep -q "Reconocido correctamente: Super Mario Odyssey (0100000000010000)" "$TMP/positive.log"
grep -q -- "--title-id" "$TMP/package-args.txt"
grep -q "0100000000010000" "$TMP/package-args.txt"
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

echo "OK: Odyssey se acepta y Mario Kart se rechaza antes del empaquetado."
