# Compilar WAA / ComT-Deluxe con nx2ARM

## Requisitos

- JDK 17.
- Python 3.12.
- .NET SDK 10.
- Android SDK: plataforma 36 y 37 Canary, Build Tools 36.0.0, NDK r27c.
- GitHub CLI autenticado para descargar el payload público de nx2ARM.

Clona la rama consolidada con submódulos:

```bash
git clone --branch restore/waa-nx2arm-no-peanuts --recurse-submodules https://github.com/Lixmodz/ComT-Deluxe.git
cd ComT-Deluxe
git submodule update --init --recursive
```

## Workflow completo

Ejecuta **ComT-Deluxe Android runtime APK** desde GitHub Actions. El workflow:

1. Inicializa el submódulo nx2ARM fijado.
2. Aplica el puente de driver Vulkan con `scripts/patch-nx2arm-runtime.sh`.
3. Aplica la marca WAA y los ajustes de interfaz con `scripts/patch-waa-runtime.py`.
4. Valida integración con `scripts/verify-engine-integration.sh`.
5. Descarga el rootfs ARM64 público, prepara toolchain, Python, .NET y recursos.
6. Compila herramientas nativas y payload de nx2ARM.
7. Copia fuentes Android/recursos de nx2ARM al módulo ComT y compila el APK dedicado.
8. Publica `ComT-Deluxe-mario-kart-runtime-debug`.

El build Gradle aislado sin payload no es suficiente. La aplicación necesita el payload completo y las bibliotecas nativas de nx2ARM.

## Validación real

La validación de integración no demuestra que el juego arranque. Después de instalar el APK en el POCO F7 Ultra:

- Importa tus propios archivos locales de juego, Prod.keys, firmware y driver Vulkan.
- Ejecuta la preparación y revisa el log completo.
- Comprueba que se genere un paquete válido con el Title ID `0100152000022000`.
- Inicia el juego y verifica que supere el logotipo y llegue al menú principal.

Si falla, conserva el log y diagnostica la causa; no marques el juego como funcional por una compilación correcta.

## Privacidad

No subas dumps, Prod.keys, firmware, RomFS, shaders, partidas ni paquetes generados a GitHub o Actions. Conserva avisos GPL-3.0-or-later y las licencias de terceros de nx2ARM.
