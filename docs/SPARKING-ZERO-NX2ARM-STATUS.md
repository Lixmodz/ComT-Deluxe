# DRAGON BALL: Sparking! ZERO — nx2ARM integration

## Profile already present in the base

The supplied `nx2arm-profiles-rolling-r1` bundle identifies source commit
`cedaee93d1736c6098d67eb9f846486ba6e2acb5`. The Sparking! ZERO title ID is
`010035F022078000`, and its `game.tsv` is included in the pinned nx2ARM tree
and copied into this repository under `profiles/nx2arm-rolling/`.

The game profile describes update 2.0.76 (v327680), Unreal Engine 5.1.1,
NVN, CRIWARE, IoStore/Pak, memory layout, shader groups, depth mode and frame
rate behavior. The rolling README documents Mac testing through the tutorial
battle; that is not evidence of Android playability.

## How ComT uses the existing engine

ComT now selects either Mario Kart 8 Deluxe (`0100152000022000`) or
Sparking! ZERO (`010035F022078000`). Both use the same integrated
`PortService.start` / nx2ARM preparation pipeline. The engine scans the
selected game content, resolves its Title ID, and loads the matching
`game.tsv`.

For a title with a game profile but no Android profile, nx2ARM's
`--experimental` path creates a temporary experimental `android.tsv`
inside its build workspace. ComT already starts the preparation service with
the experimental flag enabled. Therefore a manually authored Sparking
`android.tsv` is not a prerequisite for attempting preparation.

## Diagnóstico del primer intento Android

El primer intento del dispositivo terminó en la etapa 4/8, `UE shader decode`,
con el mensaje de que RomFS contiene Unreal paks pero ninguno contiene un
shader code archive. Esto no demuestra que falten archivos del usuario ni que
la ruta de RomFS esté mal.

El perfil declara Unreal Engine 5.1.1 con IoStore. La documentación técnica
consultada para el mismo síntoma identifica un caso específico de Sparking!
ZERO: sus shaders están inline en contenedores IoStore cifrados, no en los
shader code archives que espera el decodificador antiguo. La corrección requiere
soporte del motor en `uepak.py` y `shader_split.py` para leer esos índices y
contenedores y reconocer los registros LSLG de UE 5.1. No se debe resolver
inventando rutas, omitiendo la etapa ni marcando el paquete como válido.

Estado: causa técnica identificada; el backport del soporte de UE 5.1 aún debe
integrarse y probarse. No declarar reparado hasta que la prueba de preparación
termine y genere un paquete verificable.

## Diagnóstico exportable

ComT guarda el registro completo de una preparación fallida en el almacenamiento
privado de la aplicación y ofrece la acción **EXPORTAR LOG COMPLETO** para
guardarlo mediante el selector de documentos de Android. El archivo exportado
debe incluir el Title ID, estado final, mensaje de error y todas las líneas
disponibles del registro nx2ARM.

## What remains unverified

- The supplied profile's Mac test notes do not prove Android compatibility.
- A successful preparation/package validation does not prove the game reaches
  its title screen or gameplay on Android.
- The Sparking! ZERO package must be validated against its own Title ID and
  must never be launched as Mario Kart.
- Keep each game's selected source folder and prepared package separate.
- Do not claim Android playability until tested on-device.

## Local files

Game content, firmware, keys, generated data and saves remain on the user's
device. The repository and CI must never receive private game dumps or keys.
