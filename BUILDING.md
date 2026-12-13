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

Comprueba que existe:

```
vendor/droidplay-core/scripts/build_android_from_nsp.py
vendor/droidplay-core/dm/games/0100152000022000/README.md
```

## 2. Requisitos del entorno

El script upstream documenta estos requisitos para compilar Android:

- Linux x86_64 recomendado para esta guía.
- Python 3 con `lz4`, `capstone`, `fonttools`, `zbic` y `backports.zstd` cuando corresponda.
- .NET SDK 10.
- Android SDK y NDK.
- CMake 3.22, Android build-tools y adb.
- JDK con `keytool`.
- Herramientas de compilación que comprueba `--check`.

Consulta también `vendor/droidplay-core/dm/android/README.md` y el README raíz del upstream. No se debe asumir que Termux en Android puede sustituir sin cambios el entorno x86_64 completo.

## 3. Preparar archivos propios

Usa una copia del juego que poseas y extrae los archivos mediante tus propios medios. El perfil registrado de Mario Kart 8 Deluxe indica que necesita:

- Juego base.
- Actualización 4.0.0 (v1441792).
- Actualización 4.0.1 (v1507328).
- Tu propio `prod.keys` para entradas NSP/XCI.

No compartas esos archivos ni las claves. El workflow de GitHub no los necesita ni los recibe.

## 4. Ejecutar la compilación

```bash
export PROD_KEYS="$HOME/keys/prod.keys"
./scripts/build-game-apk.sh "/ruta/a/la/carpeta-del-juego" "./build"
```

También puedes pasar un archivo NUP compatible como primer argumento; para NUP el wrapper no solicita `prod.keys`.

El wrapper ejecuta primero la comprobación de requisitos upstream y después:

```bash
python3 vendor/droidplay-core/scripts/build_android_from_nsp.py \
  "/ruta/a/la/carpeta-del-juego" \
  -k "$PROD_KEYS" \
  --game-apk \
  --out "./build" \
  --progress json
```

## 5. Resultado y límites

`--game-apk` es el modo upstream para empaquetar un juego como aplicación propia. No garantiza que todo quepa dentro de un único APK: el empaquetador contempla RomFS/DLC externos y límites de tamaño. Revisa todos los archivos que genere y las instrucciones del empaquetador antes de instalar.

La compilación no está validada hasta que el proceso termine correctamente y el APK resultante se instale y ejecute en el dispositivo objetivo.
