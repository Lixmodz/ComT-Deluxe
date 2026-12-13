#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
NX="$ROOT/vendor/nx2arm/android/app/src/main/java/com/nx/android"
SERVICE="$NX/PortService.kt"
RUNNER="$NX/data/PortRunner.kt"
[[ -f "$SERVICE" && -f "$RUNNER" ]] || { echo "Nx2Arm Android source is missing" >&2; exit 1; }

# Nx2Arm remains the Gradle root, but WAA's app and the isolated Peanuts runtime are sibling projects.
SETTINGS="$ROOT/vendor/nx2arm/android/settings.gradle.kts"
[[ -f "$SETTINGS" ]] || { echo "Nx2Arm Gradle settings are missing" >&2; exit 1; }
python3 - "$SETTINGS" "$ROOT" <<'PY'
from pathlib import Path
import sys

settings = Path(sys.argv[1])
root = sys.argv[2]
text = settings.read_text()
app_plugin = '    id("com.android.application") version "9.4.1" apply false\\n'
if 'id("com.android.library")' not in text:
    if app_plugin not in text:
        raise SystemExit("Could not find the Android application plugin declaration in Nx2Arm settings.")
    text = text.replace(app_plugin, app_plugin + '    id("com.android.library") version "9.4.1" apply false\\n', 1)
app_project = f'project(":app").projectDir = file("{root}/app")'
if app_project not in text:
    text += f'\\n// WAA app module\\n{app_project}\\n'
if 'include(":peanuts-runtime")' not in text:
    text += '\\ninclude(":peanuts-runtime")\\n'
peanuts_project = f'project(":peanuts-runtime").projectDir = file("{root}/peanuts-runtime")'
if peanuts_project not in text:
    text += peanuts_project + '\\n'
settings.write_text(text)
PY

python3 - "$SERVICE" "$RUNNER" <<'PY'
from pathlib import Path
import sys

service = Path(sys.argv[1])
runner = Path(sys.argv[2])
s = service.read_text()
r = runner.read_text()

if 'const val DRIVER = "driver"' not in s:
    pairs = [
        ('        const val BUILD_CORE = "buildcore"\n',
         '        const val BUILD_CORE = "buildcore"\n        const val DRIVER = "driver"\n'),
        ('            buildCore: String = "",\n',
         '            buildCore: String = "",\n            vulkanDriver: String = "",\n'),
        ('            if (buildCore.isNotBlank()) i.putExtra(BUILD_CORE, buildCore)\n',
         '            if (buildCore.isNotBlank()) i.putExtra(BUILD_CORE, buildCore)\n            if (vulkanDriver.isNotBlank()) i.putExtra(DRIVER, vulkanDriver)\n'),
    ]
    for old, new in pairs:
        if old not in s:
            raise SystemExit(f"PortService patch anchor missing: {old!r}")
        s = s.replace(old, new, 1)
    lines = s.splitlines()
    for i, line in enumerate(lines):
        if 'intent.getStringExtra(BUILD_CORE) ?: "",' in line:
            indent = line[:len(line) - len(line.lstrip())]
            lines.insert(i + 1, indent + 'intent.getStringExtra(DRIVER) ?: "",')
            break
    else:
        raise SystemExit("PortService patch anchor missing: BUILD_CORE extra")
    s = "\n".join(lines) + "\n"
    service.write_text(s)

if 'vulkanDriver: String = ""' not in r:
    pairs = [
        ('        buildCore: String = "",\n        onEnd: () -> Unit,\n',
         '        buildCore: String = "",\n        vulkanDriver: String = "",\n        onEnd: () -> Unit,\n'),
        ('            sharedFont, firmware, mtReplay, lowMem, buildCore)\n',
         '            sharedFont, firmware, mtReplay, lowMem, buildCore, vulkanDriver)\n'),
        ('                     lowMem: Boolean = false, buildCore: String = ""): List<String> {\n',
         '                     lowMem: Boolean = false, buildCore: String = "", vulkanDriver: String = ""): List<String> {\n'),
        ('            if (buildCore.isNotBlank()) args += listOf("--config", buildCore.trim())\n',
         '            if (buildCore.isNotBlank()) args += listOf("--config", buildCore.trim())\n            if (vulkanDriver.isNotBlank()) args += listOf("--vulkan-driver", vulkanDriver.trim())\n'),
    ]
    for old, new in pairs:
        if old not in r:
            raise SystemExit(f"PortRunner patch anchor missing: {old!r}")
        r = r.replace(old, new, 1)
    runner.write_text(r)

print("Nx2Arm bridge patch applied.")
PY
