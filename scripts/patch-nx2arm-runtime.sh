#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
NX="$ROOT/vendor/nx2arm/android/app/src/main/java/com/nx/android"
SERVICE="$NX/PortService.kt"
RUNNER="$NX/data/PortRunner.kt"
[[ -f "$SERVICE" && -f "$RUNNER" ]] || { echo "Nx2Arm Android source is missing" >&2; exit 1; }

python3 - "$SERVICE" "$RUNNER" <<'PY'
from pathlib import Path
import re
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
    import re
    pattern = r'(?m)^(\\s*)intent\\.getStringExtra\\(BUILD_CORE\\) \\?: "",    ]
    for old, new in pairs:
        if old not in s:
            raise SystemExit(f"PortService patch anchor missing: {old!r}")
        s = s.replace(old, new, 1)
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

print("Nx2Arm bridge patch applied (firmware already supported; Vulkan driver argument added).")
PY

    s, count = re.subn(pattern, lambda m: m.group(0) + "\\n" + m.group(1) + 'intent.getStringExtra(DRIVER) ?: "",', s, count=1)
    if count != 1:
        raise SystemExit("PortService patch anchor missing: BUILD_CORE extra")
    ]
    for old, new in pairs:
        if old not in s:
            raise SystemExit(f"PortService patch anchor missing: {old!r}")
        s = s.replace(old, new, 1)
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

print("Nx2Arm bridge patch applied (firmware already supported; Vulkan driver argument added).")
PY
