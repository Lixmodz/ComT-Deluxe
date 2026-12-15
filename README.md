# ComT-Deluxe — DRAGON BALL: Sparking! ZERO

Port experimental de **DRAGON BALL: Sparking! ZERO** para Android, basado en DroidPlay Core 0.8.14.

> Este repositorio prepara una compilación individual del motor para el juego. No contiene el juego, firmware, claves ni archivos protegidos.

## Objetivo

Adaptar ComT-Deluxe desde el perfil anterior de Mario Kart 8 Deluxe a una aplicación Android individual para **DRAGON BALL: Sparking! ZERO**, conservando DroidPlay Core como motor.

| Dato | Valor |
|---|---|
| Juego | DRAGON BALL: Sparking! ZERO |
| Title ID | `010035F022078000` |
| Actualización de referencia | 2.0.76 / v327680 |
| Perfil | `vendor/droidplay-core/dm/games/010035F022078000` |
| Motor del juego | Unreal Engine 5.1.1 |
| ABI | `arm64-v8a` |
| API gráfica | Vulkan |
| Dispositivo objetivo | POCO F7 Ultra / Adreno 830 |

## Fuente integrada

DroidPlay Core está fijado como submódulo Git en el tag `v0.8.14`, commit `f9c4792d9a86ba67381562739c069f40d037943f`. La carpeta del submódulo contiene el código completo y el perfil original; así evitamos duplicar archivos o alterar el código del motor.

- [DroidPlay Core v0.8.14](https://github.com/enjoyerofslop/droidplay-core/tree/v0.8.14)
- [Perfil de DRAGON BALL: Sparking! ZERO](https://github.com/enjoyerofslop/droidplay-core/tree/v0.8.14/dm/games/010035F022078000)

## Estado de compatibilidad conocido

El README del perfil upstream registra una prueba en macOS que llegó al combate tutorial contra Vegeta y reporta funcionamiento a 60 y 120 FPS en esa plataforma. El propio perfil indica que el contenido posterior al inicio del tutorial sigue sin probar.

**Esto no demuestra compatibilidad Android.** La ejecución en Android, especialmente en Adreno 830/POCO F7 Ultra, queda pendiente de compilación e instalación real. No se marcará como funcional solo porque el APK compile.

## Validación automática

El workflow [Validate Sparking ZERO port](.github/workflows/validate-port.yml) comprueba la presencia del submódulo y del perfil objetivo, sus metadatos principales y la sintaxis del wrapper. También puedes ejecutar localmente:

```bash
bash scripts/validate-sparking-profile.sh
```

Esta validación es estática: **no compila el juego, no procesa archivos de juego y no prueba la ejecución en Android**.

## Preparar una compilación local

Consulta [BUILDING.md](BUILDING.md) para los requisitos del entorno y el uso del wrapper.

El builder upstream identifica el juego por el Title ID de los archivos de entrada y usa el perfil correspondiente de `dm/games/<title-id>`. La compilación debe realizarse localmente con archivos propios; no se deben subir archivos del juego al repositorio ni a GitHub Actions.

## APK y datos externos

El wrapper solicita `--game-apk --romfs-beside`: el APK y el archivo `.romfs` se generan por separado para que los datos grandes no queden dentro del APK. El archivo RomFS debe conservarse junto a la compilación y seleccionarse en el dispositivo según el flujo del motor.

## GitHub Actions

GitHub Actions valida la configuración y la sintaxis del proyecto. **No compila el juego ni recibe archivos personales**: la compilación real requiere los archivos locales del usuario.

## Seguridad y licencias

No subas al repositorio, Actions ni artefactos públicos archivos NSP/XCI/NUP, claves, firmware, RomFS, DLC, partidas privadas ni APK que contengan datos del juego.

DroidPlay Core declara licencia MIT; los componentes de terceros conservan sus propias licencias y avisos. ComT-Deluxe no está afiliado a Nintendo, Bandai Namco ni Spike Chunsoft.
