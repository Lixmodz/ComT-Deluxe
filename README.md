# ComT-Deluxe — DRAGON BALL: Sparking! ZERO

Port experimental de **DRAGON BALL: Sparking! ZERO** para Android, basado en DroidPlay Core 0.8.14.

Este repositorio contiene la configuración del juego y el wrapper de compilación. El código del host y del constructor Android se obtiene mediante el submódulo DroidPlay Core. No es un proyecto Gradle independiente.

## Objetivo

Adaptar ComT-Deluxe desde Mario Kart 8 Deluxe a una aplicación Android individual para **DRAGON BALL: Sparking! ZERO**, conservando DroidPlay Core como motor.

| Dato | Valor |
|---|---|
| Juego | DRAGON BALL: Sparking! ZERO |
| Title ID / Program ID | `010035F022078000` |
| Actualización objetivo | 2.0.76 / `v327680` |
| Perfil | `vendor/droidplay-core/dm/games/010035F022078000` |
| Motor del juego | Unreal Engine 5.1.1 |
| Paquete Android generado | `org.nxnative.game.t010035f022078000` |
| ABI | `arm64-v8a` |
| API gráfica | Vulkan |
| Dispositivo objetivo de prueba | POCO F7 Ultra / Adreno 830 |

## Fuente integrada

DroidPlay Core está fijado como submódulo Git en el tag `v0.8.14`, commit `f9c4792d9a86ba67381562739c069f40d037943f`.

- [DroidPlay Core v0.8.14](https://github.com/enjoyerofslop/droidplay-core/tree/v0.8.14)
- [Perfil de Sparking! ZERO](https://github.com/enjoyerofslop/droidplay-core/tree/v0.8.14/dm/games/010035F022078000)
- [Host Android y su estado técnico](https://github.com/enjoyerofslop/droidplay-core/blob/v0.8.14/dm/android/README.md)

## Estado de compatibilidad

El README upstream del perfil registra pruebas en macOS hasta el combate tutorial contra Vegeta. El propio perfil indica que el contenido posterior al inicio del tutorial sigue sin probar.

**No existe en ese informe una prueba Android de Sparking! ZERO.** La ejecución en Android, incluida la del POCO F7 Ultra, sigue pendiente. No se marcará como funcional solo porque el APK compile.

## Compilación protegida contra perfiles equivocados

`scripts/build-game-apk.sh`:
- Comprueba dependencias del constructor.
- Lee la identidad de la entrada mediante el modo informativo upstream.
- Rechaza entradas cuyo Title ID no sea `010035F022078000`.
- Exige la versión objetivo `v327680`.
- Rechaza perfiles provisionales.
- Solicita una APK individual y un RomFS externo.

Prepara las herramientas de compilación en Linux x86_64 con `bash scripts/setup-build-env.sh`. Consulta [BUILDING.md](BUILDING.md) para los requisitos y el procedimiento local.

## Validación automática

El validador comprueba el perfil, los metadatos, el paquete Android esperado y la sintaxis del wrapper. GitHub Actions comprueba además la revisión exacta del submódulo.

Esta validación estática no compila el juego ni prueba su ejecución.

## APK y datos externos

El constructor upstream genera la APK individual y, con `--romfs-beside`, coloca un RomFS grande junto a ella. Ambos resultados pertenecen a la misma compilación y deben conservarse juntos.

## Seguridad y licencias

No subas al repositorio, Actions ni artefactos públicos archivos del juego, claves, firmware, RomFS, DLC, partidas privadas ni APK que contengan datos del juego.

DroidPlay Core declara licencia MIT; los componentes de terceros conservan sus propias licencias y avisos. ComT-Deluxe no está afiliado a Nintendo, Bandai Namco ni Spike Chunsoft.
