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

Comprueba que existen:

```
vendor/droidplay-core/scripts/build_android_from_nsp.py
vendor/droidplay-core/dm/games/0100152000022000/README.md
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

En los entornos compatibles, su opción `--setup` puede instalar parte de las dependencias que falten. Consulta también `vendor/droidplay-core/dm/android/README.md`.

## 3. Preparar una copia propia del juego

Usa una copia del juego que poseas y extrae los archivos mediante tus propios medios. El perfil registrado de Mario Kart 8 Deluxe indica que requiere:

- Juego base.
- Actualización 4.0.0 (v1441792).
- Actualización 4.0.1 (v1507328).

El informe Android incluido en el perfil upstream describe una prueba distinta, hecha con base + 4.0.1 y un perfil derivado; no demuestra que el perfil registrado funcione con solo esa actualización.

El empaquetador acepta:
- Una carpeta con NSP/XCI (requiere tu archivo local `prod.keys`).
- Una carpeta dump ya extraída (no requiere claves).
- Un contenedor NUP compatible (no requiere claves).

No subas dumps, claves ni contenido del juego al repositorio o a GitHub Actions.

## 4. Crear la aplicación individual

Para una carpeta NSP/XCI:

```bash
export PROD_KEYS="$HOME/keys/prod.keys"
./scripts/build-game-apk.sh "/ruta/a/la/carpeta-del-juego" "./build"
```

El script `build-comt-deluxe.sh` aplica temporalmente la interfaz vertical ComT-Deluxe al `GameStart` nativo y después ejecuta el constructor real. El parche restaura los archivos upstream al terminar, incluso si falla la compilación. La pantalla inicial queda vertical y el juego conserva su orientación horizontal. El APK resultante es la app dedicada (no un wrapper que abre otra app).

Para una carpeta dump o un archivo NUP compatible, no es necesario definir `PROD_KEYS`:

```bash
./scripts/build-comt-deluxe.sh "/ruta/a/la/carpeta-dump-o-archivo.nup" "./build"
```

El wrapper ejecuta primero `--check` y después el comando upstream:

```bash
python3 vendor/droidplay-core/scripts/build_android_from_nsp.py \
  "/ruta/a/la/entrada" \
  [-k "$PROD_KEYS"] \
  --game-apk --romfs-beside --out "./build" --progress json
```

## 5. APK y RomFS

Mario Kart 8 Deluxe tiene un RomFS muy grande (el perfil documenta unos 12.1 GB para la prueba Android). Por eso el wrapper usa `--romfs-beside`: mantiene el APK pequeño y deja un archivo `.romfs` al lado. El usuario debe colocar ese archivo en el dispositivo y seleccionarlo una vez desde la aplicación, según el flujo de juego individual del motor.

El resultado no es necesariamente un único APK autosuficiente: se necesitan el APK y su archivo RomFS externo. Revisa todos los archivos generados antes de instalar.

## 6. Estado de validación

GitHub Actions solo valida el submódulo fijado, el perfil, la configuración y la sintaxis del wrapper. No compila un juego porque los dumps y claves personales no se almacenan en GitHub. La compilación real queda pendiente hasta ejecutarse en un host compatible con los archivos propios del usuario.

El APK no se considera terminado hasta que la compilación termine correctamente, se instale y se pruebe en el dispositivo objetivo.


## Límite del flujo Android

La preparación de NSP/XCI y la traducción de shaders todavía se ejecutan durante la compilación en un host Linux x86_64 compatible. La app instalada realiza el desempaquetado y validación de sus assets en el primer inicio y solicita el RomFS externo si no cabe en el APK. La selección de una carpeta en Android no sustituye el procesamiento de NSP/XCI del constructor. La interfaz integrada tampoco incorpora aún pantallas funcionales de importación de drivers, prod.keys o firmware; `prod.keys` se usa localmente en la fase de compilación y nunca se empaqueta ni se publica.
