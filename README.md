# WAA / ComT-Deluxe

Launcher Android experimental dedicado exclusivamente a **Mario Kart 8 Deluxe**.

- Title ID: `0100152000022000`.
- Interfaz WAA en vertical; actividad del juego en horizontal.
- **Folder Game**, importación local de Prod.keys, firmware y drivers Vulkan.
- **nx2ARM** es el único motor/preparador; sus servicios Android se integran en el APK ComT.
- La biblioteca se limita a Mario Kart 8 Deluxe.
- El inicio directo solo se habilita después de validar el paquete preparado.

## Arquitectura consolidada

- **UI:** WAA / ComT-Deluxe.
- **Motor:** nx2ARM, submódulo `vendor/nx2arm`, fijado al commit `ac679f3aa1a3d6b41d590e409c692a04e8734bf5`.
- **Preparación:** `PortService` y `PortRunner` de nx2ARM.
- **Puente Vulkan:** `scripts/patch-nx2arm-runtime.sh`, que entrega la ruta del driver seleccionado al preparador.
- **Personalización WAA:** `scripts/patch-waa-runtime.py`, aplicada durante CI.
- **Validación:** `scripts/verify-engine-integration.sh`, comprueba integración, perfil y ausencia de componentes Peanuts Native.

No se usa Peanuts Native ni DroidPlay Core como backend.

## Estado de Mario Kart 8 Deluxe

**Experimental; no confirmado como jugable.** La revisión fijada de nx2ARM contiene el perfil base, pero no un `android.tsv` upstream. El perfil candidato incluido procede de otro reporte y no está validado en el POCO F7 Ultra (Adreno 830).

No se considerará terminado porque la APK compile o porque se genere un paquete. La prueba decisiva es que el juego supere el logotipo y llegue al menú principal en el teléfono.

## Compilación

El workflow `.github/workflows/android-apk.yml` aplica los puentes WAA/nx2ARM, prepara el payload ARM64 y compila el APK dedicado. Artefacto esperado: `ComT-Deluxe-mario-kart-runtime-debug`.

La compilación Gradle aislada sin payload no produce una aplicación funcional. Consulta [BUILDING.md](BUILDING.md) y [docs/NX2ARM-RUNTIME-INTEGRATION.md](docs/NX2ARM-RUNTIME-INTEGRATION.md).

## Privacidad

Usa únicamente tus propios archivos. Dumps NSP/XCI/NSZ/XCZ, Prod.keys, firmware, RomFS, DLC, partidas y paquetes generados deben permanecer en el dispositivo; no se suben al repositorio ni a GitHub Actions.
