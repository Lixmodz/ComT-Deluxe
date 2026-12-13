# Integración WAA + nx2ARM

## Arquitectura

- WAA / ComT-Deluxe es la interfaz Android dedicada a Mario Kart 8 Deluxe.
- nx2ARM es el único motor y preparador del juego.
- Las fuentes Android, servicios y recursos nx2ARM se incorporan al módulo ComT durante GitHub Actions.
- `PortService` y `PortRunner` realizan la preparación local.
- El puente de driver Vulkan transmite la ruta del driver seleccionado.
- El perfil externo Android permanece marcado como experimental.

## Flujo

1. El usuario selecciona Folder Game y los recursos locales.
2. ComT copia/importa los recursos al almacenamiento privado según el flujo Android.
3. El servicio nx2ARM prepara el título.
4. ComT valida el resultado y el Title ID antes de guardar la ruta del paquete.
5. El acceso directo intenta abrir únicamente el paquete verificado de Mario Kart 8 Deluxe.

## Comprobaciones de integración

`scripts/verify-engine-integration.sh` comprueba que:

- El submódulo está fijado a la revisión esperada.
- Existen el CLI, el pipeline de portabilidad y el servicio Android nx2ARM.
- El workflow aplica los puentes de driver y WAA.
- El manifiesto registra la aplicación y el servicio.
- ComT llama a PortService, importa recursos y valida el paquete.
- El perfil candidato sigue en estado experimental.
- No existen componentes Peanuts Native ni archivos privados del juego.

## Límite de compatibilidad

La integración de código y la compilación del APK no prueban que Mario Kart 8 Deluxe sea jugable. La revisión fijada no incluye un perfil Android upstream para este título. La confirmación requiere preparar el juego en el POCO F7 Ultra, iniciar el proceso, superar el logotipo y llegar al menú principal.
