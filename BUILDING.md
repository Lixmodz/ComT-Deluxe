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
```

## 2. Requisitos del entorno

El proyecto upstream requiere un entorno de compilación de escritorio. Esta guía está escrita para Linux x86_64:

- Python 3 con los módulos que enumera el script `--check` (`lz4`, `capstone`, `fonttools`, `zbic` y zstd).
- .NET SDK 10.
- Android SDK con NDK, CMake 3.22, build-tools 36.0.0 y plataforma android-35.
- JDK (17 o posterior), `keytool`, `javac`.
- Android platform-tools (`adb`).
- Ninja / CMake y herramientas de compilación disponibles en el host.

Comprueba los requisitos con:

```bash
python3 vendor/droidplay-core/scripts/build_android_from_nsp.py --check
```

Consulta también `vendor/droidplay-core/dm/android/README.md`.

## 3. Perfil del juego

- Juego: DRAGON BALL: Sparking! ZERO.
- Title ID: `010035F022078000`.
- Versión de referencia del perfil: 2.0.76 (v327680).
- Perfil upstream: `vendor/droidplay-core/dm/games/010035F022078000`.
- Motor: Unreal Engine 5.1.1.

El perfil upstream documenta una prueba en macOS hasta el combate tutorial contra Vegeta. No documenta una prueba Android de este juego. Por tanto, esta adaptación es experimental y la compatibilidad Android debe verificarse en el dispositivo; compilar el APK no demuestra que el juego llegue al menú o funcione durante el juego.

## 4. Preparar una compilación local

Usa únicamente archivos de una copia del juego que poseas y mantenlos en tu propio dispositivo/entorno. No compartas archivos protegidos, claves ni datos privados con el repositorio o GitHub Actions.

El wrapper ejecuta el comprobador de dependencias y después el builder de DroidPlay Core:

```bash
./scripts/build-game-apk.sh "/ruta/a/tu/entrada-local" "./build"
```

El builder upstream identifica el juego mediante el Title ID de la entrada y busca el perfil correspondiente en `dm/games/<title-id>`. Asegúrate de que la entrada corresponda a Sparking! ZERO y que el perfil objetivo esté presente en el submódulo fijado.

## 5. APK y RomFS

El wrapper usa `--game-apk --romfs-beside`. El resultado puede contener un APK y un archivo `.romfs` separado; no es necesariamente un APK autosuficiente. Conserva ambos artefactos de la misma compilación. En el primer inicio, el motor solicita seleccionar los datos externos cuando corresponda.

## 6. Validación

GitHub Actions valida el submódulo fijado, la presencia del perfil objetivo y la sintaxis del wrapper. No compila el juego porque los archivos personales no se almacenan en GitHub.

La validación final requiere:
1. Compilación local terminada sin errores.
2. Instalación del APK en el POCO F7 Ultra.
3. Selección correcta de los datos externos.
4. Inicio del juego y comprobación del menú principal.
5. Prueba de una sesión real y revisión de logs.

Hasta completar esas pruebas, el estado seguirá siendo **experimental / no verificado en Android**.
