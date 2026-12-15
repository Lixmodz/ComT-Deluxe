# Compilar ComT-Deluxe — DRAGON BALL: Sparking! ZERO

## 1. Preparar el código

Clona el repositorio incluyendo el submódulo:

```bash
git clone --recurse-submodules -b port/sparking-zero https://github.com/Lixmodz/ComT-Deluxe.git
cd ComT-Deluxe
```

Si ya lo clonaste sin submódulos:

```bash
git submodule update --init --recursive
```

Comprueba que existen:

```
vendor/droidplay-core/scripts/build_android_from_nsp.py
vendor/droidplay-core/dm/games/010035F022078000/README.md
vendor/droidplay-core/dm/games/010035F022078000/game.tsv
vendor/droidplay-core/dm/games/010035F022078000/shader_map.tsv
```

## 2. Validación estática

Ejecuta:

```bash
bash scripts/validate-sparking-profile.sh
```

El validador comprueba la sintaxis del wrapper, el submódulo, los archivos del perfil, Title ID, Program ID, versión, nombre, módulos, configuración de paquete Android y opciones del empaquetador. GitHub Actions comprueba además la revisión exacta del submódulo.

Esta validación no compila el juego ni demuestra compatibilidad Android.

## 3. Requisitos del entorno de compilación

El builder upstream requiere un entorno de escritorio. Esta guía está escrita para Linux x86_64:

- Python 3 con `lz4`, `capstone`, `fonttools`, `zbic`, `PySide6` y soporte zstd (`compression.zstd` o `backports.zstd`).
- .NET SDK 10.
- Android SDK con NDK, CMake 3.22, build-tools 36.0.0 y plataforma android-35.
- JDK con `keytool` y `javac`.
- Android platform-tools (`adb`).
- Ninja / CMake y herramientas de compilación disponibles en el host.

Prepara el entorno con el script que usa el setup oficial de DroidPlay Core:

```bash
bash scripts/setup-build-env.sh
```

El script crea un entorno Python aislado en `.venv`, instala los módulos Python del proyecto y ejecuta `build_android_from_nsp.py --setup` para instalar JDK, .NET SDK y Android SDK. El instalador puede solicitar que aceptes la licencia del Android SDK; esa aceptación debe hacerla el usuario.

Para comprobar manualmente los requisitos:

```bash
.venv/bin/python vendor/droidplay-core/scripts/build_android_from_nsp.py --check
```

Consulta también `vendor/droidplay-core/dm/android/README.md` para los detalles del host Android.

## 4. Perfil y aplicación objetivo

- Juego: DRAGON BALL: Sparking! ZERO.
- Title ID / Program ID: `010035F022078000`.
- Versión de referencia: 2.0.76 (`v327680`).
- Perfil: `vendor/droidplay-core/dm/games/010035F022078000`.
- Motor: Unreal Engine 5.1.1.
- ABI: `arm64-v8a`; gráficos: Vulkan.
- Identificador de paquete generado por el builder: `org.nxnative.game.t010035f022078000`.

El perfil upstream documenta una prueba en macOS hasta el combate tutorial contra Vegeta. No documenta una prueba Android de Sparking! ZERO. La compatibilidad Android permanece sin verificar.

## 5. Preparar una compilación local

El wrapper usa automáticamente `.venv/bin/python` cuando existe. Ejecuta primero `bash scripts/setup-build-env.sh` en Linux x86_64.

El wrapper realiza estos pasos:
1. Comprueba dependencias.
2. Ejecuta el modo informativo del builder para comprobar que la entrada corresponde al Title ID de Sparking! ZERO.
3. Comprueba que esté disponible la versión objetivo `v327680`.
4. Detiene el proceso si detecta otro juego, una versión distinta o un perfil provisional.
5. Solicita al builder upstream una APK individual y el RomFS externo.

Ejemplo:

```bash
./scripts/build-game-apk.sh "/ruta/a/tu/entrada-local" "./build"
```

Si el entorno local necesita un archivo de claves para leer la entrada, configura `PROD_KEYS` apuntando a tu archivo local antes de ejecutar el wrapper. No compartas ese archivo ni lo subas al repositorio, a Actions o a artefactos públicos.

## 6. APK y RomFS

El builder genera una aplicación Android individual con el paquete derivado del Title ID. Con `--romfs-beside`, el RomFS se coloca junto al APK como archivo externo; no es un APK autosuficiente. Conserva ambos resultados de la misma compilación.

Este repositorio no contiene un proyecto Gradle independiente: utiliza el constructor Android nativo de DroidPlay Core en el submódulo fijado.

## 7. Prueba final en Android

La prueba decisiva sigue pendiente:
1. Compilación local terminada sin errores.
2. Instalación del APK y disponibilidad del RomFS externo.
3. Inicio de la aplicación en el POCO F7 Ultra.
4. Confirmación de que el juego llega al menú principal.
5. Revisión de logs, controles, audio y estabilidad durante una sesión.

Hasta completar esas pruebas, el estado seguirá siendo **experimental / no verificado en Android**.

## Seguridad

Utiliza únicamente archivos a los que tengas derecho de acceso. No subas al repositorio ni a GitHub Actions archivos de juego, claves, firmware, datos privados ni contenido de terceros.
