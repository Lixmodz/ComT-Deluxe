# ComT-Deluxe

Port experimental de juegos individuales para Android, basado en DroidPlay Core 0.8.14.

> Este repositorio prepara una compilación individual del motor para el juego seleccionado. No contiene juegos, firmware, claves ni archivos protegidos.

## Juegos con perfil registrado

| Juego | Title ID | Actualización objetivo | Perfil |
|---|---|---|---|
| Mario Kart 8 Deluxe | `0100152000022000` | 4.0.1 (v1507328) | `vendor/droidplay-core/dm/games/0100152000022000` |
| Super Mario Odyssey | `0100000000010000` | 1.4.1 (v393216) | `vendor/droidplay-core/dm/games/0100000000010000` |

El empaquetador upstream identifica el juego por su Title ID y carga el perfil correspondiente. El wrapper de ComT-Deluxe ya no debe asumir que toda entrada es Mario Kart: usa el mismo motor y el mismo flujo `--game-apk` para cualquiera de los perfiles registrados.

## Fuente integrada

DroidPlay Core está fijado como submódulo Git en el tag `v0.8.14`, commit `f9c4792d9a86ba67381562739c069f40d037943f`. Los dos perfiles están incluidos en ese submódulo; no duplicamos ni modificamos el código del motor.

- [DroidPlay Core v0.8.14](https://github.com/enjoyerofslop/droidplay-core/tree/v0.8.14)
- [Perfil de Mario Kart 8 Deluxe](https://github.com/enjoyerofslop/droidplay-core/tree/v0.8.14/dm/games/0100152000022000)
- [Perfil de Super Mario Odyssey](https://github.com/enjoyerofslop/droidplay-core/tree/v0.8.14/dm/games/0100000000010000)

## Contenido y compatibilidad

Usa únicamente contenido de tus propias copias y mantén tus archivos privados fuera del repositorio y de GitHub Actions.

- **Mario Kart 8 Deluxe:** el perfil registrado especifica el juego base y las actualizaciones 4.0.0 (v1441792) y 4.0.1 (v1507328).
- **Super Mario Odyssey:** el perfil registrado especifica el juego base y la actualización 1.4.1 (v393216).

Que el perfil sea reconocido y que el empaquetado termine no garantiza que todo el juego funcione. El README upstream de Odyssey todavía documenta tres geometry shaders que no se traducen, además de otros límites abiertos. La compatibilidad real debe probarse en el dispositivo.

## Compilar localmente

En Linux x86_64 con las dependencias de DroidPlay instaladas:

```bash
./scripts/build-game-apk.sh "/ruta/a/la/entrada-del-juego" "./build"
```

Para entradas NSP/XCI, configura la ruta a tus propias claves localmente mediante `PROD_KEYS`. El wrapper admite también una carpeta dump ya preparada o un contenedor NUP compatible, según lo acepte el empaquetador upstream.

El resultado puede incluir un APK y un archivo RomFS externo. El usuario debe conservar ambos y seleccionar el RomFS desde la aplicación cuando corresponda.

## GitHub Actions

El workflow valida ambos perfiles y que el submódulo esté fijado en la revisión esperada. **No compila juegos ni recibe dumps o claves personales**: la compilación se realiza localmente para mantener esos archivos privados.

## Seguridad y licencias

No subas a GitHub, Actions ni artefactos públicos archivos de juegos, claves, firmware, RomFS, DLC, partidas privadas ni APK que contengan datos del juego.

DroidPlay Core declara licencia MIT; los componentes de terceros conservan sus propias licencias y avisos. ComT-Deluxe no está afiliado a Nintendo.
