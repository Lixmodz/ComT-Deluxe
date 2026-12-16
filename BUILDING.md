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

Comprueba que existen el empaquetador y el perfil de Odyssey:

```
vendor/droidplay-core/scripts/build_android_from_nsp.py
vendor/droidplay-core/dm/games/0100000000010000/README.md
vendor/droidplay-core/dm/games/0100000000010000/game.tsv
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

## 3. Juego y versión

Esta variante de ComT-Deluxe está dedicada únicamente a **Super Mario Odyssey**:

| Juego | Title ID | Contenido requerido |
|---|---|---|
| Super Mario Odyssey | `0100000000010000` | Juego base + actualización 1.4.1 (v393216) |

El motor original identifica el juego mediante su Title ID y carga el perfil registrado de Odyssey. Mario Kart 8 Deluxe ya no forma parte de la configuración de esta variante.

La versión upstream v0.8.14 reporta una prueba de la ruta Metro de Odyssey en Adreno 830. El perfil aún documenta algunos límites gráficos, por lo que no es una certificación de una partida completa. El wrapper consulta primero el Title ID y verifica que el perfil de Odyssey se haya cargado antes de compilar.

Usa contenido de tu propia copia. No subas juegos, claves ni archivos protegidos al repositorio o a GitHub Actions.

## 4. Crear la aplicación individual

```bash
./scripts/build-game-apk.sh "/ruta/a/la/entrada-de-odyssey" "./build"
```

Para entradas NSP/XCI, configura localmente `PROD_KEYS` con la ruta a tus propias claves. El wrapper ejecuta primero `--check` y después llama al empaquetador upstream con `--game-apk --xapk`. El XAPK incluye el APK y el OBB con el RomFS para que la actividad GameStart encuentre los datos automáticamente al primer inicio.

El empaquetador también acepta las otras entradas que soporte la versión upstream, como una carpeta dump o un contenedor NUP compatible.

## 5. Instalar y abrir el juego

El resultado es un paquete `.xapk`, no un APK independiente. Instala el XAPK completo con un instalador compatible para que Android coloque el OBB en la ubicación esperada por la aplicación. Al abrirla, GameStart debe localizar el RomFS incluido y continuar al juego sin pedir que lo selecciones manualmente.

No instales únicamente el APK extraído del XAPK: sin el OBB correspondiente, GameStart no encontrará los datos y mostrará el selector de RomFS. Conserva juntos el APK y el OBB si necesitas reinstalar.

## 6. Validación

GitHub Actions valida la configuración exclusiva de Odyssey, su perfil, la revisión fijada del submódulo y el wrapper de compilación mediante pruebas automatizadas. No compila el juego ni procesa claves personales.

El APK/XAPK no se considera terminado hasta que la compilación real termine correctamente, se instale y se pruebe en el dispositivo.
