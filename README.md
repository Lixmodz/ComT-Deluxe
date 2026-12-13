# ComT-Deluxe

Proyecto experimental para crear una app Android vertical dedicada exclusivamente a **Mario Kart 8 Deluxe**.

> La integración del motor aún está en desarrollo. La APK actual es una interfaz de prueba, no una versión jugable.

## Objetivo

- Juego único: Mario Kart 8 Deluxe.
- Title ID: `0100152000022000`.
- Pantalla de inicio vertical; juego en horizontal.
- Selector **Folder Game**.
- Apartados de drivers, Prod.keys, firmware y ajustes.
- Preparación local y arranque directo solo después de validar el paquete del juego.

## Fuentes

- **Nx2Arm**: submódulo `vendor/nx2arm`, fijado al commit `ac679f3aa1a3d6b41d590e409c692a04e8734bf5`. Es la base prevista para el preparador Android que corre en el propio teléfono.
- **DroidPlay Core 0.8.14**: `vendor/droidplay-core`, conservado como referencia de compatibilidad y rendimiento en Adreno 830; no es el backend conectado a ComT.

Consulta [el estado de integración Nx2Arm](docs/NX2ARM-RUNTIME-INTEGRATION.md).

## Estado técnico

- La app Compose tiene la interfaz inicial y selectores SAF.
- El perfil Android externo encontrado para MK8D se marca **experimental**; no está incluido en la rama Nx2Arm fijada ni validado en el POCO F7 Ultra.
- La rama Nx2Arm contiene el perfil de juego y sus datos, pero no tiene `android.tsv` para MK8D.
- El preparador Nx2Arm y su payload Android todavía no están enlazados con ComT.
- El arranque automático está desactivado hasta que exista una preparación real validada.
- No hay APK jugable ni prueba de ejecución en el POCO todavía.

## GitHub Actions

El workflow comprueba que el submódulo Nx2Arm esté fijado, que el perfil y los metadatos coincidan y compila únicamente la interfaz de prueba. El artefacto se etiqueta como **launcher shell**. No se suben juegos, claves, firmware, RomFS ni datos privados a GitHub.

## Archivos privados

Usa únicamente copias y archivos propios. Mantén localmente los dumps, claves, firmware, partidas, shaders y paquetes preparados. No los subas al repositorio ni a Actions.

Nx2Arm se distribuye bajo GPL-3.0-or-later y conserva sus avisos y licencias de terceros. DroidPlay Core declara MIT. ComT-Deluxe no está afiliado a Nintendo.
