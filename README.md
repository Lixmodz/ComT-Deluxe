# ComT-Deluxe

Proyecto experimental para preparar una compilación Android individual de **Mario Kart 8 Deluxe** usando DroidPlay Core como motor upstream.

## Objetivo

Generar una aplicación Android instalable para uso personal a partir de una copia del juego que el usuario haya extraído de su propia consola Nintendo Switch.

## Perfil objetivo

- Juego: Mario Kart 8 Deluxe
- Title ID: `0100152000022000`
- Actualización objetivo: 4.0.1 (v1507328)
- Perfil upstream: `dm/games/0100152000022000`
- GPU de prueba objetivo: Qualcomm Adreno 830

## Requisitos importantes

- Una copia propia del juego extraída de una consola que poseas.
- Los archivos de actualización requeridos por el perfil (el README upstream indica 4.0.0 y 4.0.1).
- Tu propio archivo `prod.keys`.
- Un entorno de compilación x86_64 compatible con los requisitos de DroidPlay Core.

**No subas al repositorio, a GitHub Actions ni a artefactos compartidos archivos NSP/XCI, claves, firmware, RomFS ni APK empaquetados con contenido del juego.** Este repositorio solo contendrá código, configuración y documentación.

## Estado actual

- [x] Repositorio creado.
- [x] Perfil inicial de Mario Kart 8 Deluxe registrado.
- [ ] Integrar el código fuente upstream de forma reproducible.
- [ ] Preparar el entorno de compilación.
- [ ] Validar el perfil con los archivos locales del propietario.
- [ ] Compilar y probar el APK en el dispositivo.

## Upstream y licencia

Este proyecto se apoya en [DroidPlay Core](https://github.com/enjoyerofslop/droidplay-core). Revisa su licencia y conserva sus avisos de copyright al integrar o modificar su código. ComT-Deluxe no está afiliado a Nintendo ni a los desarrolladores del juego.
