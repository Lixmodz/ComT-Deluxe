package com.lixmodz.comtdeluxe

import android.content.Context
import java.io.File

/**
 * Capability metadata for Sparking! ZERO, kept separate from the Mario Kart/Peanuts runtime.
 *
 * A profile is not proof of a usable Android backend. The game must have an Android host
 * built for its own title ID and an explicitly validated runtime before ComT may launch it.
 */
data class SparkingZeroProfile(
    val titleId: String,
    val name: String,
    val targetUpdate: String,
    val upstreamProfile: String,
    val upstreamAndroidProfile: String,
    val androidBackend: String,
    val androidHostLibrary: String,
    val status: String,
    val androidRuntime: String,
    val executionValidated: Boolean,
) {
    fun launchBlockReason(nativeLibraryDir: File): String? {
        if (status != "playable") {
            return "El perfil de $name sigue en estado '$status'."
        }
        if (upstreamAndroidProfile != "present" || androidBackend != "ready") {
            return "El motor de Sparking! ZERO aún no tiene un perfil Android y backend nativo integrados."
        }
        if (androidRuntime != "ready" || !executionValidated) {
            return "El runtime Android de Sparking! ZERO todavía no está validado."
        }
        if (!File(nativeLibraryDir, androidHostLibrary).isFile) {
            return "Falta la biblioteca nativa propia de Sparking! ZERO: $androidHostLibrary."
        }
        return null
    }

    companion object {
        private const val ASSET = "profiles/sparking-zero/android.tsv"

        fun load(context: Context): SparkingZeroProfile =
            parse(context.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() })

        internal fun parse(text: String): SparkingZeroProfile {
            val values = linkedMapOf<String, String>()
            text.lineSequence().forEach { raw ->
                val line = raw.trimEnd('\r')
                if (line.isBlank() || line.trimStart().startsWith("#")) return@forEach
                val key = line.substringBefore('\t').trim()
                val value = line.substringAfter('\t', "").trim()
                if (key.isNotEmpty() && value.isNotEmpty()) values[key] = value
            }
            fun required(key: String) = values[key]?.takeIf(String::isNotBlank)
                ?: error("El perfil Sparking! ZERO no define '$key'.")
            return SparkingZeroProfile(
                titleId = required("title_id"),
                name = required("name"),
                targetUpdate = required("target_update"),
                upstreamProfile = required("upstream_profile"),
                upstreamAndroidProfile = required("upstream_android_profile"),
                androidBackend = required("android_backend"),
                androidHostLibrary = required("android_host_library"),
                status = required("status"),
                androidRuntime = required("android_runtime"),
                executionValidated = required("android_execution_validated").toBooleanStrict(),
            )
        }
    }
}
