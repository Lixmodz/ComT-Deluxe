# ComT-Deluxe

Port experimental de **Mario Kart 8 Deluxe** para Android, basado en DroidPlay Core 0.8.14.

> Este repositorio prepara una compilación individual del motor para el juego. No contiene el juego, firmware, claves ni archivos protegidos.

## Objetivo

Crear una aplicación Android independiente para Mario Kart 8 Deluxe usando el sistema oficial `--game-apk` del motor upstream.

| Dato | Valor |
|---|---|
| Juego | Mario Kart 8 Deluxe |
| Title ID | `0100152000022000` |
| Actualización objetivo | 4.0.1 / v1507328 |
| Perfil | `vendor/droidplay-core/dm/games/0100152000022000` |
| ABI | `arm64-v8a` |
| API gráfica | Vulkan |
| Dispositivo de prueba | POCO F7 Ultra / Adreno 830 |

## Fuente integrada

DroidPlay Core está fijado como submódulo Git en el tag `v0.8.14`, commit `f9c4792d9a86ba67381562739c069f40d037943f`. La carpeta del submódulo contiene el código completo y el perfil original; así evitamos duplicar miles de archivos o alterar el código del motor.

- [DroidPlay Core v0.8.14](https://github.com/enjoyerofslop/droidplay-core/tree/v0.8.14)
- [Perfil original de Mario Kart 8 Deluxe](https://github.com/enjoyerofslop/droidplay-core/tree/v0.8.14/dm/games/0100152000022000)

## Requisitos del juego

El README del perfil registrado indica que necesita el juego base y las actualizaciones **4.0.0 (v1441792) y 4.0.1 (v1507328)**. No se debe confundir con una prueba Android documentada que utilizó un perfil derivado de 4.0.1.

Necesitas extraer tus propios archivos de una copia que poseas y usar tus propias claves. Consulta [BUILDING.md](BUILDING.md).

## Compilar localmente

En Linux x86_64 con las dependencias de DroidPlay instaladas:

```bash
export PROD_KEYS="$HOME/keys/prod.keys"
./scripts/build-game-apk.sh "/ruta/a/tu/carpeta NSP" "./build"
```

La carpeta de entrada debe contener los archivos del juego y las actualizaciones requeridas. El script también admite un contenedor NUP compatible; en ese caso no se pasa `prod.keys`.

El resultado incluye el APK y un archivo RomFS externo: el perfil documenta un RomFS de unos 12.1 GB, por lo que el wrapper usa `--romfs-beside` para mantener pequeño el APK. El usuario debe seleccionar ese archivo RomFS en el dispositivo.

## GitHub Actions

El workflow valida la configuración y que el submódulo/perfil estén presentes. **No compila el juego ni recibe dumps o claves personales**: la compilación del juego se hace localmente para mantener esos archivos privados.

## Seguridad y licencias

No subas a GitHub, Actions ni artefactos públicos archivos NSP/XCI/NUP, `prod.keys`, firmware, RomFS, DLC, saves privados ni APK que contengan datos del juego.

DroidPlay Core declara licencia MIT; los componentes de terceros conservan sus propias licencias y avisos. ComT-Deluxe no está afiliado a Nintendo.


## Flujo de inicio solicitado

La aplicación está diseñada para un solo título y debe seguir esta secuencia:

1. En el primer inicio, el usuario elige **Folder Game** mediante el selector de carpetas de Android.
2. El runtime analiza y prepara los archivos localmente, conservando el progreso y los datos preparados en el almacenamiento privado de la app.
3. Solo cuando el runtime confirma que la preparación terminó correctamente, ComT-Deluxe inicia Mario Kart 8 Deluxe automáticamente.
4. En aperturas posteriores, ComT-Deluxe consulta al runtime si los datos preparados siguen válidos. Si lo están, solicita el inicio directo sin repetir la preparación.
5. Si faltan datos o la validación falla, vuelve al estado de preparación y explica qué debe corregirse.

La interfaz Android conserva las referencias SAF a la carpeta y a los recursos seleccionados. También se añadió `MarioKartStartupCoordinator`, que define la secuencia y el contrato entre la app y el motor. **Este contrato todavía no es un runtime funcional**: la implementación Android de DroidPlay Core, la preparación real y el lanzamiento del proceso siguen pendientes. La app no debe marcar el juego como preparado ni simular un arranque hasta que esa integración responda correctamente.
