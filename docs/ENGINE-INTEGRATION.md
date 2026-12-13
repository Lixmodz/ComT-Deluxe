# ComT-Deluxe: integración real del motor

## Estado verificado

La APK Gradle actual solo compila la interfaz Compose. No incluye el motor nativo de Mario Kart 8 Deluxe, por lo que no puede ejecutar el juego por sí sola.

El submódulo fijado en `vendor/droidplay-core` contiene el runtime Android real:
- `dm/android/front_android.c` y `dm/android/CMakeLists.txt`: frontend Android y host nativo Vulkan.
- `dm/android/java/org/nxnative/android/GameStart.java`: actividad dedicada que valida y desempaqueta `assets/game/` al almacenamiento privado en el primer inicio, conserva una marca de versión y abre el RomFS desde APK/OBB/URI.
- `dm/android/java/org/nxnative/android/GameActivity.java`: NativeActivity que carga el host.
- `dm/android/tools/build_apk.py`: empaqueta el host, las clases Java, manifiesto y datos del juego en una APK dedicada.
- `scripts/build_android_from_nsp.py`: preprocesa el dump, reescribe el código del juego y traduce shaders antes de construir la APK.

## Límite importante

El flujo upstream no convierte una carpeta NSP/XCI en un juego ejecutable dentro de Android en tiempo de ejecución. La preparación pesada ocurre en un entorno Linux x86_64 con Android NDK, Python y dependencias de compilación. El host nativo también se compila específicamente para el perfil del juego. Por eso guardar una URI SAF en Compose no equivale a instalar/preparar el juego.

No se deben subir dumps del juego ni prod.keys a GitHub Actions ni al repositorio. El flujo debe aceptar archivos del propietario localmente.

## Arquitectura objetivo de una sola APK

1. Usar el empaquetador de DroidPlay como base de la APK final, porque es quien produce el host nativo y el paquete `assets/game/`.
2. Incorporar la interfaz ComT-Deluxe como actividad inicial dentro de ese mismo paquete, conservando `GameStart` y `GameActivity` como parte del runtime.
3. Adaptar la selección `Folder Game` para aceptar una carpeta ya preparada por el pipeline compatible, o crear un preparador Android real que replique el proceso de escritorio. No marcar una carpeta como lista solo por guardar su URI.
4. Mantener Drivers, Prod.keys, Firmware y Settings como opciones separadas. Las claves deben permanecer en almacenamiento privado del dispositivo.
5. En el primer inicio, validar el perfil, los archivos requeridos y el RomFS; desempaquetar los recursos y solo después abrir el juego. En los siguientes inicios, verificar la marca y los archivos antes de iniciar directamente.

## Próximo trabajo técnico

- Reemplazar la APK wrapper Gradle como producto final por una única APK basada en `build_apk.py`.
- Añadir la actividad ComT-Deluxe al proceso de empaquetado y al manifiesto dedicado.
- Mantener el host `libdmhost_0100152000022000.so` y los recursos generados por el pipeline oficial.
- Añadir pruebas de empaquetado y de instalación limpia/actualización antes de publicar un APK.
- No declarar el juego funcional hasta probar la APK combinada en un dispositivo Android real.
