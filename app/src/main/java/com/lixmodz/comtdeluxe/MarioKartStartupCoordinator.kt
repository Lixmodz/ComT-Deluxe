package com.lixmodz.comtdeluxe

/**
 * Contrato entre la interfaz de ComT-Deluxe y el runtime dedicado de Mario Kart 8 Deluxe.
 *
 * La app solo debe marcar una instalación como preparada cuando el motor haya validado
 * sus datos persistentes. No se debe inferir "preparado" por el mero hecho de guardar
 * una URI de carpeta.
 */
interface MarioKartRuntime {
    /** Comprueba en el dispositivo que los datos preparados siguen completos y utilizables. */
    suspend fun isPrepared(): Boolean

    /** Analiza/importa los archivos elegidos y prepara los datos persistentes del juego. */
    suspend fun prepare(gameFolderUri: String, progress: (Int, String) -> Unit): PreparationResult

    /** Arranca el título dedicado. Devuelve error si el runtime no puede iniciarlo. */
    suspend fun launch(): LaunchResult
}

sealed interface PreparationResult {
    data object Ready : PreparationResult
    data class NeedsFiles(val message: String) : PreparationResult
    data class Failed(val message: String) : PreparationResult
}

sealed interface LaunchResult {
    data object Started : LaunchResult
    data class Failed(val message: String) : LaunchResult
}

/**
 * Orquesta el comportamiento de inicio solicitado:
 * - si ya está preparado, intenta iniciar directamente;
 * - si no, prepara primero y solo inicia después de recibir Ready.
 *
 * La implementación concreta de MarioKartRuntime debe conectarse al motor real.
 */
class MarioKartStartupCoordinator(
    private val runtime: MarioKartRuntime
) {
    suspend fun open(
        gameFolderUri: String?,
        progress: (Int, String) -> Unit
    ): StartupResult {
        if (runtime.isPrepared()) {
            return when (val launch = runtime.launch()) {
                LaunchResult.Started -> StartupResult.LaunchedDirectly
                is LaunchResult.Failed -> StartupResult.Error(launch.message)
            }
        }

        if (gameFolderUri.isNullOrBlank()) {
            return StartupResult.SelectGameFolder
        }

        return when (val preparation = runtime.prepare(gameFolderUri, progress)) {
            PreparationResult.Ready -> when (val launch = runtime.launch()) {
                LaunchResult.Started -> StartupResult.PreparedAndLaunched
                is LaunchResult.Failed -> StartupResult.Error(launch.message)
            }
            is PreparationResult.NeedsFiles -> StartupResult.NeedsFiles(preparation.message)
            is PreparationResult.Failed -> StartupResult.Error(preparation.message)
        }
    }
}

sealed interface StartupResult {
    data object LaunchedDirectly : StartupResult
    data object PreparedAndLaunched : StartupResult
    data object SelectGameFolder : StartupResult
    data class NeedsFiles(val message: String) : StartupResult
    data class Error(val message: String) : StartupResult
}
