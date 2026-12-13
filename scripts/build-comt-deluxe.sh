#!/usr/bin/env bash
set -Eeuo pipefail
cat >&2 <<'MSG'
ComT-Deluxe: este constructor antiguo pertenece a la ruta DroidPlay (--game-apk).
No construye el preparador on-device de Nx2Arm y no debe usarse para generar
una APK ComT jugable.

El backend Nx2Arm está fijado en vendor/nx2arm, pero su payload y sus servicios
Android aún no están integrados en la app ComT. Consulta:
  docs/NX2ARM-RUNTIME-INTEGRATION.md

Por ahora GitHub Actions solo genera la interfaz de prueba (launcher shell).
MSG
exit 2
