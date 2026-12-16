# Compilar ComT-Deluxe

## 1. Preparar el código

Clona el repositorio incluyendo el submódulo:

```bash
git clone --recurse-submodules https://github.com/Lixmodz/ComT-Deluxe.git
cd ComT-Deluxe
```

Si ya lo clonaste sin submódulos:

```bash
git submodule update --init --recursive
```

Comprueba que existen el empaquetador y los dos perfiles:

```
vendor/droidplay-core/scripts/build_android_from_nsp.py
vendor/droidplay-core/dm/games/0100152000022000/README.md
vendor/droidplay-core/dm/games/0100000000010000/README.md
```

## 2. Requisitos del entorno

El proyecto upstream requiere un entorno de compilación de escritorio. La guía está escrita para Linux x86_64:

- Python 3 con los módulos que enumera el script `--check` (`lz4`, `capstone`, `fonttools`, `zbic`, `PySide6` y zstd).
- .NET SDK 10.
- Android SDK con NDK, CMake 3.22, build-tools 36.0.0 y plataforma android-35.
- JDK (17 o posterior), `keytool`, `javac`.
- Android platform-tools (`adb`).
- Ninja / CMake y herramientas de compilación disponibles en el host.

El script upstream puede comprobar los requisitos:

```bash
python3 vendor/droidplay-core/scripts/build_android_from_nsp.py --check
```

## 3. Perfiles y versiones

El motor identifica el juego mediante el Title ID y carga el perfil registrado que corresponda:

| Juego | Title ID | Contenido requerido por el perfil |
|---|---|---|
| Mario Kart 8 Deluxe | `0100152000022000` | Base + 4.0.0 (v1441792) + 4.0.1 (v1507328) |
| Super Mario Odyssey | `0100000000010000` | Base + 1.4.1 (v393216) |

La presencia del perfil permite reconocer y procesar el contenido compatible, pero no garantiza que el juego arranque o funcione completamente. Odyssey mantiene limitaciones documentadas en su perfil upstream, incluidas tres geometry shaders que no se traducen.

Usa contenido de tus propias copias. No subas juegos, claves ni archivos protegidos al repositorio o a GitHub Actions.

## 4. Crear la aplicación individual

Para una entrada compatible:

```bash
./scripts/build-game-apk.sh "/ruta/a/la/entrada-del-juego" "./build"
```

Para entradas NSP/XCI, configura localmente `PROD_KEYS` con la ruta a tus propias claves. El wrapper ejecuta primero `--check` y después llama al empaquetador upstream con `--game-apk --romfs-beside`. El motor detecta el perfil por el Title ID, por lo que el mismo flujo sirve para ambos juegos.

El empaquetador también acepta las otras entradas que soporte la versión upstream, como una carpeta dump o un contenedor NUP compatible.

## 5. APK y RomFS

El resultado no necesariamente es un único APK autosuficiente: el flujo `--romfs-beside` puede dejar un archivo `.romfs` junto al APK para mantener reducido el tamaño de la aplicación. Conserva ambos artefactos y sigue el selector de RomFS de la aplicación cuando corresponda.

## 6. Validación

GitHub Actions valida la configuración, los dos perfiles registrados y la revisión fijada del submódulo. No compila juegos ni procesa claves personales.

El APK no se considera terminado hasta que la compilación real termine correctamente, se instale y se pruebe en el dispositivo objetivo.
