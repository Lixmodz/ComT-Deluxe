# Estado de compilación de ComT-Deluxe

## APK actual

La acción de GitHub `.github/workflows/android-apk.yml` valida la referencia de Nx2Arm y compila la interfaz Compose:

```bash
gradle :app:assembleDebug
```

El resultado se publica como artefacto **ComT-Deluxe-launcher-shell-debug**. Es una interfaz de prueba: no contiene el payload Nx2Arm, no prepara el juego y no es jugable.

## Dependencias de código

Clona el repositorio con los submódulos:

```bash
git clone --recurse-submodules https://github.com/Lixmodz/ComT-Deluxe.git
cd ComT-Deluxe
git checkout feature/mario-kart-android-app
git submodule update --init --recursive
```

- `vendor/nx2arm`: preparador Android on-device y runtime objetivo.
- `vendor/droidplay-core`: referencia separada; no es el backend de ComT.

Verificación disponible:

```bash
bash scripts/verify-engine-integration.sh
```

## Por qué aún no se genera una APK jugable

Nx2Arm no es una dependencia Gradle pequeña. Su APK necesita un payload grande que contiene rootfs Linux, Python, toolchain ARM64, componentes .NET y bibliotecas Vulkan. Además, la app ComT aún no incorpora sus servicios Android, el proceso de portabilidad, el almacenamiento del data pack ni la actividad de juego de Nx2Arm.

El perfil de juego de Mario Kart 8 Deluxe existe en la rama fijada, pero falta `android.tsv`. El perfil candidato de otra rama se conserva como experimental y no se considera validado.

## Siguiente trabajo necesario

1. Integrar el payload y los componentes Android de Nx2Arm respetando GPL-3.0-or-later y todos los avisos de terceros.
2. Adaptar la biblioteca y el proceso de portabilidad para aceptar únicamente el Title ID `0100152000022000`.
3. Incorporar un perfil Android coherente con la versión y el runtime fijados.
4. Validar que el portador genera un paquete de datos íntegro.
5. Conectar la apertura directa del juego y probarla en el POCO F7 Ultra.

No uses el script legado de DroidPlay para afirmar que ComT usa el preparador on-device de Nx2Arm. No subas dumps, Prod.keys, firmware ni paquetes del juego a GitHub Actions.
