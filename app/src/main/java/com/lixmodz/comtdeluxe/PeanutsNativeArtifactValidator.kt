package com.lixmodz.comtdeluxe

import java.io.File

/**
 * Strict readiness gate for a Peanuts Native Android pack for Mario Kart 8 Deluxe.
 *
 * This intentionally validates the real upstream pack layout instead of treating a saved folder URI
 * or the existence of a .nup input as proof that preparation completed. It does not launch the game.
 */
object PeanutsNativeArtifactValidator {
    const val MARIO_KART_TITLE_ID = "0100152000022000"

    data class Result(val ready: Boolean, val reason: String) {
        companion object {
            fun ready() = Result(true, "Peanuts Native pack and ARM64 host validated.")
            fun blocked(reason: String) = Result(false, reason)
        }
    }

    fun validate(packDirectory: File, nativeLibraryDirectory: File): Result {
        if (!packDirectory.isDirectory) return Result.blocked("No existe el directorio del pack Peanuts Native.")
        val manifest = File(packDirectory, "pack.tsv")
        if (!manifest.isFile || manifest.length() == 0L) {
            return Result.blocked("Falta pack.tsv; el preparador no terminó.")
        }

        val rows = linkedMapOf<String, MutableList<String>>()
        return try {
            manifest.useLines { lines ->
                lines.forEach { raw ->
                    val line = raw.trimEnd('\r')
                    if (line.isBlank() || line.trimStart().startsWith("#")) return@forEach
                    val split = line.split('\t', limit = 2)
                    if (split.size == 2 && split[0].isNotBlank()) {
                        rows.getOrPut(split[0]) { mutableListOf() }.add(split[1])
                    }
                }
            }
            fun one(key: String) = rows[key]?.firstOrNull().orEmpty()
            if (one("format") != "1") return Result.blocked("Formato de pack desconocido o incompleto.")
            if (one("target") != "android") return Result.blocked("El pack no fue preparado para Android.")
            if (one("title_id").uppercase() != MARIO_KART_TITLE_ID) {
                return Result.blocked("El pack no corresponde a Mario Kart 8 Deluxe.")
            }
            if (rows.containsKey("simulated")) return Result.blocked("El pack es simulado y no se puede iniciar.")
            val modules = one("modules").split(Regex("\\s+")).filter { it.isNotBlank() }
            if (modules.isEmpty() || "main" !in modules) {
                return Result.blocked("El pack no contiene el módulo principal del juego.")
            }
            for (module in modules) {
                val binary = File(packDirectory, "$module.patched.bin")
                val key = File(packDirectory, "$module.android.key")
                if (!binary.isFile || binary.length() == 0L || !key.isFile || key.length() == 0L) {
                    return Result.blocked("El módulo $module está incompleto; reanuda o repara la preparación.")
                }
            }
            val mainBuild = rows["build"].orEmpty().any { it.startsWith("main=") && it.substringAfter('=').isNotBlank() }
            if (!mainBuild) return Result.blocked("El pack no identifica la versión del código principal.")

            val shaderLibraries = File(packDirectory, "shaders").listFiles()
                .orEmpty().filter { it.isDirectory && it.name.startsWith("v-") }
                .map { File(it, "dmsh_vk.lib") }.filter { it.isFile && it.length() > 0L }
            if (shaderLibraries.isEmpty()) {
                return Result.blocked("No se encontró una biblioteca Vulkan de shaders válida.")
            }

            val hostNames = listOf("libnxhost_$MARIO_KART_TITLE_ID.so", "libnxhost.so")
            val launchNames = listOf("libnxlaunch_$MARIO_KART_TITLE_ID.so", "libnxlaunch.so")
            if (hostNames.none { File(nativeLibraryDirectory, it).isFile && File(nativeLibraryDirectory, it).length() > 0L }) {
                return Result.blocked("Falta el host nativo ARM64 de Peanuts Native.")
            }
            if (launchNames.none { File(nativeLibraryDirectory, it).isFile && File(nativeLibraryDirectory, it).length() > 0L }) {
                return Result.blocked("Falta el puente JNI de lanzamiento de Peanuts Native.")
            }
            if (!File(nativeLibraryDirectory, "libnximport.so").let { it.isFile && it.length() > 0L }) {
                return Result.blocked("Falta el importador JNI de Peanuts Native.")
            }
            for (library in listOf("libnxadreno.so", "libhook_impl.so", "libmain_hook.so")) {
                val file = File(nativeLibraryDirectory, library)
                if (!file.isFile || file.length() == 0L) {
                    return Result.blocked("Falta el componente Vulkan $library de Peanuts Native.")
                }
            }
            Result.ready()
        } catch (e: Exception) {
            Result.blocked("No se pudo validar el pack Peanuts Native: ${e.message ?: e.javaClass.simpleName}")
        }
    }
}
