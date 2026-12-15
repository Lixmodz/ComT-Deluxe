# WAA / ComT-Deluxe

Launcher Android experimental para **Mario Kart 8 Deluxe** y **DRAGON BALL: Sparking! ZERO**.

- Mario Kart 8 Deluxe: Title ID `0100152000022000`.
- Sparking! ZERO: Title ID `010035F022078000`, actualización 2.0.76 (v327680).
- Interfaz WAA en vertical; actividad del juego en horizontal.
- **Folder Game**, importación local de Prod.keys, firmware y drivers Vulkan.
- **nx2ARM** es el único motor/preparador; sus servicios Android se integran en el APK ComT.
- Cada juego conserva su carpeta y paquete preparado por Title ID.
- El inicio directo solo se habilita después de validar el paquete preparado.

## Arquitectura

- **UI:** WAA / ComT-Deluxe.
- **Motor:** fork propio [Lixmodz/nx2arm](https://github.com/Lixmodz/nx2arm), submódulo `vendor/nx2arm`, commit `364321b1183e46b005beb62dfe3a377ceb76a8c8`.
- **Rama del motor:** `feature/sparking-zero-ue51-inline-shaders`.
- **Preparación:** `PortService` y `PortRunner` de nx2ARM.
- **Puente Vulkan:** `scripts/patch-nx2arm-runtime.sh`, que entrega la ruta del driver seleccionado al preparador.
- **Personalización WAA:** `scripts/patch-waa-runtime.py`, aplicada durante CI.
- **Validación:** `scripts/verify-engine-integration.sh`, comprueba los dos perfiles, el lector UE5.1 y la ausencia de componentes Peanuts Native.

No se usa Peanuts Native ni DroidPlay Core como backend.

## Estado de compatibilidad

**Mario Kart 8 Deluxe:** experimental; no se considera jugable hasta que supere el logotipo y llegue al menú principal en el teléfono.

**Sparking! ZERO:** experimental. El motor incluye ahora un lector dedicado para índices PAK cifrados, contenedores IoStore y tablas de shaders inline de Unreal Engine 5.1. La integración Android aún necesita prueba real con la versión 2.0.76; compilar la APK no demuestra que el juego arranque.

La prueba decisiva para ambos juegos es iniciar el paquete en el POCO F7 Ultra y comprobar el paso al menú principal. Si falla, se conserva el log y se corrige la causa; no se marca como funcional por una compilación correcta.

## Compilación

El workflow `.github/workflows/android-apk.yml` aplica los puentes WAA/nx2ARM, prepara el payload ARM64 y compila el APK dedicado. Artefacto esperado: `ComT-Deluxe-sparking-zero-runtime-debug`.

La compilación Gradle aislada sin payload no produce una aplicación funcional. Consulta [BUILDING.md](BUILDING.md) y [docs/NX2ARM-RUNTIME-INTEGRATION.md](docs/NX2ARM-RUNTIME-INTEGRATION.md).

## Privacidad

Usa únicamente tus propios archivos. Dumps NSP/XCI/NSZ/XCZ, Prod.keys, firmware, RomFS, DLC, partidas y paquetes generados deben permanecer en el dispositivo; no se suben al repositorio ni a GitHub Actions.
