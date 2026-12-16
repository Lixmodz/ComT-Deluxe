package com.lixmodz.comtdeluxe

import android.content.Context

/**
 * Parsed metadata for the single supported title. This is profile metadata only;
 * it does not claim that the game has been ported or that a runtime is installed.
 */
data class SuperMarioOdysseyProfile(
    val status: String,
    val tested: String,
    val packageName: String,
    val orientation: String,
    val requirements: List<String>,
    val settings: Map<String, String>,
    val environment: Map<String, String>,
) {
    val isPlayableProfile: Boolean get() = status == "playable"

    companion object {
        private const val ASSET =
            "profiles/super-mario-odyssey/android.tsv"

        fun load(context: Context): SuperMarioOdysseyProfile {
            val rows = linkedMapOf<String, MutableList<String>>()
            context.assets.open(ASSET).bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { raw ->
                    val line = raw.trimEnd('\r')
                    if (line.isBlank() || line.trimStart().startsWith("#")) return@forEach
                    val key = line.substringBefore('\t').trim()
                    val value = line.substringAfter('\t', "").trim()
                    if (key.isNotEmpty() && value.isNotEmpty()) {
                        rows.getOrPut(key) { mutableListOf() }.add(value)
                    }
                }
            }
            fun one(key: String, fallback: String = "") =
                rows[key]?.firstOrNull() ?: fallback
            fun assignments(key: String): Map<String, String> =
                rows[key].orEmpty().mapNotNull { row ->
                    val split = row.split('=', limit = 2)
                    if (split.size == 2 && split[0].isNotBlank()) split[0] to split[1]
                    else null
                }.toMap()

            val profile = SuperMarioOdysseyProfile(
                status = one("status"),
                tested = one("tested"),
                packageName = one("package"),
                orientation = one("orientation", "landscape"),
                requirements = one("requires").split(' ').filter(String::isNotBlank),
                settings = assignments("setting"),
                environment = assignments("env"),
            )
            require(profile.packageName.isNotBlank()) { "El perfil no define el paquete del juego." }
            require(profile.status in setOf("playable", "wip", "boots", "experimental")) {
                "Estado de perfil desconocido: ${profile.status}"
            }
            require(profile.orientation in setOf("landscape", "any")) {
                "Orientación de perfil no compatible: ${profile.orientation}"
            }
            return profile
        }
    }
}
