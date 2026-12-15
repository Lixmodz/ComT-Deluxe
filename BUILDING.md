# Compilar WAA / ComT-Deluxe con nx2ARM

## Requisitos

- JDK 17.
- Python 3.12.
- .NET SDK 10.
- Android SDK: plataforma 36 y 37 Canary, Build Tools 36.0.0, NDK r27c.
- GitHub CLI autenticado para descargar el payload público de nx2ARM.

Clona la rama de prueba con submódulos:

```bash
git clone --branch feature/sparking-zero-nx2arm --recurse-submodules https://github.com/Lixmodz/ComT-Deluxe.git
cd ComT-Deluxe
git submodule update --init --recursive
```

## Workflow completo

Ejecuta **ComT-Deluxe Android runtime APK** desde GitHub Actions. El workflow:

1. Inicializa el submódulo nx2ARM fijado al fork `Lixmodz/nx2arm`.
2. Aplica el puente de driver Vulkan con `scripts/patch-nx2arm-runtime.sh`.
3. Aplica la marca WAA y los ajustes de interfaz con `scripts/patch-waa-runtime.py`.
4. Valida la integración, los perfiles y el lector de shaders UE5.1.
5. Descarga el rootfs ARM64 público, prepara toolchain, Python, .NET y recursos.
6. Compila herramientas nativas y payload de nx2ARM.
7. Copia fuentes Android/recursos de nx2ARM al módulo ComT y compila el APK dedicado.
8. Publica `ComT-Deluxe-sparking-zero-runtime-debug`.

El build Gradle aislado sin payload no es suficiente. La aplicación necesita el payload completo y las bibliotecas nativas de nx2ARM.

## Prueba en el teléfono

La validación de integración no demuestra que el juego arranque. Después de instalar el APK en el POCO F7 Ultra:

- Selecciona **Sparking! ZERO** en ComT.
- Importa tus propios archivos locales del juego, Prod.keys, firmware y driver Vulkan.
- Usa la versión 2.0.76 (v327680) del juego con su actualización correspondiente.
- Ejecuta la preparación y conserva el log completo.
- Comprueba que se genere un paquete válido con el Title ID `010035F022078000`.
- Inicia el juego y comprueba si supera el primer inicio y llega al menú principal.

Si falla durante la extracción de shaders, conserva el log y el diagnóstico de ComT; no marques el juego como funcional por una compilación correcta.

Mario Kart 8 Deluxe mantiene su perfil y carpeta separados bajo el Title ID `0100152000022000`.

## Privacidad

No subas dumps, Prod.keys, firmware, RomFS, shaders, partidas ni paquetes generados a GitHub o Actions. Conserva avisos GPL-3.0-or-later y las licencias de terceros de nx2ARM.
