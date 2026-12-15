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

## 2. Validación estática

Ejecuta:

```bash
bash scripts/validate-sparking-profile.sh
```

El validador comprueba:
- Sintaxis Bash del wrapper.
- Presencia y URL del submódulo DroidPlay Core.
- Presencia del perfil Sparking! ZERO.
- Title ID, Program ID, versión de referencia, nombre y módulos.
- Que el wrapper identifique el mismo Title ID y nombre.

GitHub Actions ejecuta esta misma validación al actualizar la rama o abrir un pull request hacia `main`. Esta prueba no compila el juego ni verifica compatibilidad Android.

## 3. Requisitos del entorno de compilación

El proyecto upstream requiere un entorno de compilación de escritorio. Esta guía está escrita para Linux x86_64:

- Python 3 con los módulos que enumera el script upstream `--check`.
- .NET SDK 10.
- Android SDK con NDK, CMake 3.22, build-tools 36.0.0 y plataforma android-35.
- JDK, `keytool`, `javac`.
- Android platform-tools (`adb`).
- Ninja / CMake y herramientas de compilación disponibles en el host.

Consulta también `vendor/droidplay-core/dm/android/README.md` para los requisitos oficiales del motor.

## 4. Perfil del juego

- Juego: DRAGON BALL: Sparking! ZERO.
- Title ID: `010035F022078000`.
- Versión de referencia del perfil: 2.0.76 (v327680).
- Perfil upstream: `vendor/droidplay-core/dm/games/010035F022078000`.
- Motor: Unreal Engine 5.1.1.

El perfil upstream documenta una prueba en macOS hasta el combate tutorial contra Vegeta. No documenta una prueba Android de este juego. Por tanto, esta adaptación es experimental y la compatibilidad Android debe verificarse en el dispositivo.

## 5. Límite de esta adaptación

El repositorio contiene el código del launcher y referencias al motor, no los datos del juego. No se incluyen ni se suben a GitHub archivos protegidos, claves, firmware, datos de juego ni contenido de terceros. La validación automática se limita al código y a los metadatos públicos del perfil.

## 6. Prueba final en Android

La prueba decisiva sigue pendiente:
1. Compilación legítima en un entorno local compatible.
2. Instalación del APK en el POCO F7 Ultra.
3. Comprobación de que la aplicación abre y reconoce sus recursos.
4. Verificación de que el juego llega al menú principal.
5. Revisión de logs y estabilidad durante una sesión.

Hasta completar esas pruebas, el estado seguirá siendo **experimental / no verificado en Android**.
