# Compilar ComT-Deluxe con Nx2Arm

## Requisitos locales

- JDK 17.
- Python 3.11 o superior.
- .NET SDK 10.
- Android SDK: plataforma 36, Build Tools 36.0.0 y NDK r27c (27.2.12479018).
- GitHub CLI autenticado para descargar el rootfs público de Nx2Arm.

Clona con submódulos:

```bash
git clone --recurse-submodules https://github.com/Lixmodz/ComT-Deluxe.git
cd ComT-Deluxe
git checkout feature/super-mario-odyssey-autostart
git submodule update --init --recursive
```

## Build completo

El workflow `.github/workflows/android-apk.yml` realiza el build completo y publica el APK con el runtime Nx2Arm integrado. En orden:

1. Aplica `scripts/patch-nx2arm-runtime.sh` al checkout local del submódulo fijado. El puente agrega el argumento `--vulkan-driver` a `PortService` y `PortRunner`; no modifica ni publica el repositorio upstream.
2. Descarga el rootfs ARM64 público de Nx2Arm.
3. Prepara el toolchain, Python, .NET, los módulos y los assets de la app.
4. Compila `nx_extract` y el cargador Vulkan AdrenoTools.
5. Finaliza el payload y compila el módulo ComT con las fuentes Android de Nx2Arm incluidas.
6. Publica `ComT-Deluxe-super-mario-odyssey-runtime-debug` como artefacto.

Para ejecutar la verificación de integración desde un checkout con submódulos:

```bash
bash scripts/patch-nx2arm-runtime.sh
bash scripts/verify-engine-integration.sh
```

El build Gradle aislado sin el payload no genera una app funcional: la app necesita `payload.pkg`, `manifest.json`, `payload-stamp` y `libadrenotools.so` en las ubicaciones de staging de Nx2Arm.

## Uso y límites

- La carpeta y los archivos deben estar accesibles como rutas locales de almacenamiento Android. ComT solicita permiso de acceso a todos los archivos para el flujo de portabilidad.
- Prod.keys se entrega a Nx2Arm; el firmware ZIP se importa al directorio privado de la app; el driver `.zip` o `.so` se instala en el almacenamiento privado y se pasa por `--vulkan-driver`.
- Super Mario Odyssey tiene un perfil Android `playable` en el commit fijado de Nx2Arm. El perfil upstream registra pruebas en Snapdragon 8 Elite / Adreno 830; aun así, hay que validar el arranque en el POCO F7 Ultra.
- ComT guarda la ruta del paquete solo después de que Nx2Arm indique `DONE` y el directorio de salida exista. En aperturas posteriores vuelve a pasar el Title ID al lanzador de Nx2Arm.
- El inicio del juego y la compatibilidad real deben probarse en el POCO F7 Ultra. La compilación del APK por sí sola no demuestra que el juego arranque.

No subas dumps, Prod.keys, firmware, RomFS, shaders, partidas ni paquetes generados a GitHub Actions. Conserva los avisos GPL-3.0-or-later y las licencias de terceros de Nx2Arm.
