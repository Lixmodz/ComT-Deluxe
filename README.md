# ComT-Deluxe

Port experimental de **Super Mario Odyssey** para Android, basado en DroidPlay Core 0.8.14.

> Esta compilación es dedicada a Super Mario Odyssey. Conserva el motor original de DroidPlay Core y utiliza el perfil registrado del juego. No incluye juegos, firmware, claves ni archivos protegidos.

## Juego objetivo

| Juego | Title ID | Actualización objetivo | Perfil |
|---|---|---|---|
| Super Mario Odyssey | `0100000000010000` | 1.4.1 (v393216) | `vendor/droidplay-core/dm/games/0100000000010000` |

ComT-Deluxe ya no está configurado para Mario Kart 8 Deluxe. El empaquetador upstream reconoce Odyssey por su Title ID y carga el perfil correspondiente. El flujo `--game-apk` genera una aplicación individual.

## Fuente integrada

DroidPlay Core está fijado como submódulo Git en el tag `v0.8.14`, commit `f9c4792d9a86ba67381562739c069f40d037943f`. Se conserva el motor original; este proyecto cambia la configuración para apuntar únicamente a Odyssey.

- [DroidPlay Core v0.8.14](https://github.com/enjoyerofslop/droidplay-core/tree/v0.8.14)
- [Perfil de Super Mario Odyssey](https://github.com/enjoyerofslop/droidplay-core/tree/v0.8.14/dm/games/0100000000010000)

## Contenido y compatibilidad

El perfil registrado especifica el juego base y la actualización 1.4.1 (v393216). Usa únicamente contenido de tu propia copia y mantén tus archivos privados fuera del repositorio.

La versión upstream v0.8.14 reporta una prueba de la ruta Metro de Odyssey en una GPU Adreno 830. El perfil aún documenta algunos límites gráficos, así que esa prueba no equivale a certificar una partida completa. El wrapper ahora consulta primero el Title ID y confirma que el perfil de Odyssey está cargado antes de iniciar el empaquetado.

## Compilar localmente

En Linux x86_64 con las dependencias de DroidPlay instaladas:

```bash
./scripts/build-game-apk.sh "/ruta/a/la/entrada-del-juego" "./build"
```

Para entradas NSP/XCI, configura localmente `PROD_KEYS` con la ruta a tus propias claves. El wrapper admite también una carpeta dump ya preparada o un contenedor NUP compatible, según lo acepte el empaquetador upstream.

El resultado es un paquete `.xapk` que incluye el APK y el OBB con el RomFS. Instálalo con un instalador compatible con XAPK para que Android coloque el OBB en la ubicación esperada. De ese modo, GameStart encuentra los datos automáticamente en el primer inicio y pasa al juego; instalar solo el APK sin su OBB hará que aparezca el selector de RomFS.

## GitHub Actions

El workflow valida el perfil de Odyssey y que el submódulo esté fijado en la revisión esperada. No compila el juego ni recibe dumps o claves personales: la compilación se realiza localmente para mantener esos archivos privados.

## Seguridad y licencias

No subas a GitHub, Actions ni artefactos públicos archivos de juegos, claves, firmware, RomFS, DLC, partidas privadas ni APK que contengan datos del juego.

DroidPlay Core declara licencia MIT; los componentes de terceros conservan sus propias licencias y avisos. ComT-Deluxe no está afiliado a Nintendo.
