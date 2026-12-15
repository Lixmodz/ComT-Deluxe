#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CORE="$ROOT/vendor/droidplay-core"
PROFILE="$CORE/dm/games/010035F022078000"
TSV="$PROFILE/game.tsv"
CONFIG="$ROOT/config/game.json"
WRAPPER="$ROOT/scripts/build-game-apk.sh"
SETUP="$ROOT/scripts/setup-build-env.sh"

fail() { echo "ERROR: $*" >&2; exit 1; }
pass() { echo "OK: $*"; }

[[ -f "$WRAPPER" ]] || fail "Falta scripts/build-game-apk.sh"
bash -n "$WRAPPER" || fail "El wrapper tiene errores de sintaxis Bash"
pass "Sintaxis del wrapper"
[[ -f "$SETUP" ]] || fail "Falta scripts/setup-build-env.sh"
bash -n "$SETUP" || fail "El setup tiene errores de sintaxis Bash"
pass "Sintaxis del setup de entorno"

[[ -f "$ROOT/.gitmodules" ]] || fail "Falta .gitmodules"
grep -Fq 'path = vendor/droidplay-core' "$ROOT/.gitmodules" || fail "Falta el submódulo vendor/droidplay-core"
grep -Fq 'url = https://github.com/enjoyerofslop/droidplay-core.git' "$ROOT/.gitmodules" || fail "La URL del submódulo no coincide"
[[ -d "$CORE/.git" || -f "$CORE/.git" ]] || fail "El submódulo no está inicializado; usa checkout con submodules: recursive"
pass "Submódulo DroidPlay Core inicializado"

[[ -f "$PROFILE/README.md" && -f "$TSV" && -f "$PROFILE/shader_map.tsv" ]] || fail "Falta un archivo del perfil Sparking! ZERO"
grep -Fq 'DRAGON BALL: Sparking! ZERO' "$PROFILE/README.md" || fail "El README del perfil no identifica Sparking! ZERO"
grep -Fq '010035F022078000' "$PROFILE/README.md" || fail "El README del perfil no contiene el Title ID esperado"
grep -Fq $'title_id\t010035F022078000' "$TSV" || fail "Title ID incorrecto en game.tsv"
grep -Fq $'program_id\t010035F022078000' "$TSV" || fail "Program ID incorrecto en game.tsv"
grep -Fq $'build\tv327680\t2.0.76' "$TSV" || fail "La versión de referencia 2.0.76 no coincide"
grep -Fq $'name\tDRAGON BALL: Sparking! ZERO' "$TSV" || fail "Nombre del juego incorrecto en game.tsv"
grep -Fq $'modules\tmain subsdk0 sdk' "$TSV" || fail "La lista de módulos del perfil no coincide"
pass "Metadatos del perfil (Title ID, versión, nombre y módulos)"

[[ -f "$CONFIG" ]] || fail "Falta config/game.json"
python3 - "$CONFIG" <<'PY'
import json, sys
c = json.load(open(sys.argv[1], encoding="utf-8"))
g = c["game"]
assert g["name"] == "DRAGON BALL: Sparking! ZERO"
assert g["title_id"] == "010035F022078000"
assert g["target_update"] == "2.0.76"
assert g["target_update_version"] == 327680
assert g["upstream_profile"] == "dm/games/010035F022078000"
assert c["android"]["package_id"] == "org.nxnative.game.t010035f022078000"
assert c["android"]["compatibility_status"] == "not-tested"
assert c["build"]["single_game_apk_flag"] == "--game-apk"
assert c["build"]["romfs_mode"] == "--romfs-beside"
assert c["build"]["target_package"] == "v327680"
PY
pass "Configuración del proyecto, paquete Android y versión objetivo"

grep -Fq 'GAME_TITLE_ID="010035F022078000"' "$WRAPPER" || fail "El wrapper no apunta al Title ID de Sparking! ZERO"
grep -Fq 'GAME_NAME="DRAGON BALL: Sparking! ZERO"' "$WRAPPER" || fail "El wrapper no identifica Sparking! ZERO"
grep -Fq 'TARGET_PACKAGE="v327680"' "$WRAPPER" || fail "El wrapper no fija la versión 2.0.76"
grep -Fq -- '--info' "$WRAPPER" || fail "El wrapper no valida la identidad de la entrada"
grep -Fq 'info.get("provisional", False)' "$WRAPPER" || fail "El wrapper no rechaza perfiles provisionales"
grep -Fq 'scripts/setup-build-env.sh' "$WRAPPER" || fail "El wrapper no remite al setup oficial del proyecto"
grep -Fq -- '--package "$TARGET_PACKAGE" --game-apk --romfs-beside' "$WRAPPER" || fail "El wrapper no fija la versión ni el modo de APK individual"
pass "Identidad del juego, versión y opciones del empaquetador"

echo "Validación estática completada. Esto NO compila ni prueba el juego en Android."
