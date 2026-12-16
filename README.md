# ComT-Deluxe

App Android experimental en formato vertical dedicada exclusivamente a **Super Mario Odyssey**.

- Title ID: `0100000000010000`
- Inicio de ComT en vertical; actividad de juego en horizontal.
- **Folder Game**, Prod.keys, drivers Vulkan, firmware y ajustes.
- Preparación local mediante el servicio Android de Nx2Arm.
- Tras una preparación verificada, ComT solicita el inicio del título y guarda la ruta del paquete para los siguientes arranques.

## Motor

- **Nx2Arm**: submódulo `vendor/nx2arm`, fijado al commit `ac679f3aa1a3d6b41d590e409c692a04e8734bf5`. Sus fuentes Android, recursos y servicios se compilan dentro del APK ComT.
- **DroidPlay Core 0.8.14**: `vendor/droidplay-core`, solo referencia de compatibilidad y rendimiento en Adreno 830; no es el backend.
- El botón de preparación usa `PortService` y `PortRunner` de Nx2Arm. ComT importa el driver elegido a almacenamiento privado, importa el ZIP de firmware y transmite la ruta Vulkan al preparador.
- El payload (rootfs, Python, toolchain ARM64, .NET, módulos y bibliotecas nativas) se genera en CI; no es una dependencia Gradle ligera.

Consulta [la integración del runtime](docs/NX2ARM-RUNTIME-INTEGRATION.md) y [la guía de compilación](BUILDING.md).

## Estado de compatibilidad

**Perfil Android disponible.** La revisión fijada de Nx2Arm incluye `android.tsv` para Super Mario Odyssey y lo marca como `playable`, con pruebas publicadas en Lenovo Legion Y700 (Snapdragon 8 Elite / Adreno 830 / Android 16). Aun así, el arranque debe comprobarse en el POCO F7 Ultra; una prueba en otro dispositivo no garantiza el mismo resultado.

La integración del servicio y del flujo de preparación está en el código, pero no se debe llamar jugable a la APK hasta que:
1. GitHub Actions compile el APK con el payload completo.
2. El port termine con éxito y genere un paquete válido.
3. Super Mario Odyssey arranque y se pruebe en el POCO F7 Ultra.

## GitHub Actions

El workflow `ComT-Deluxe Android runtime APK` valida la integración, aplica un pequeño puente de driver sobre el submódulo fijado, prepara el payload Nx2Arm y compila el APK dedicado. El artefacto esperado es `ComT-Deluxe-super-mario-odyssey-runtime-debug`.

Los dumps, Prod.keys, firmware personal, partidas, shaders y paquetes generados permanecen en el dispositivo. No se suben a GitHub ni a Actions.

## Licencias y archivos privados

Nx2Arm se distribuye bajo GPL-3.0-or-later; conserva sus avisos y licencias de terceros. DroidPlay Core declara MIT. ComT-Deluxe no está afiliado a Nintendo.

Usa únicamente copias y archivos propios. No publiques dumps, claves, firmware ni datos personales del juego.
