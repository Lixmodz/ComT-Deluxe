package com.lixmodz.comtdeluxe

import android.content.Context

/** Metadata for the Dying Light profile supplied by the pinned Nx2Arm revision. */
data class DyingLightProfile(
    val status: String,
    val tested: String,
    val orientation: String,
    val requirements: List<String>,
    val environment: Map<String, String>,
) {
    companion object {
        private const val ASSET = "profiles/dying-light-platinum-edition/android.tsv"

        fun load(context: Context): DyingLightProfile {
            val rows = linkedMapOf<String, MutableList<String>>()
            context.assets.open(ASSET).bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { raw ->
                    val line = raw.trimEnd('\r')
                    if (line.isBlank() || line.trimStart().startsWith("#")) return@forEach
                    val key = line.substringBefore('\t').trim()
                    val value = line.substringAfter('\t', "").trim()
                    if (key.isNotEmpty() && value.isNotEmpty()) rows.getOrPut(key) { mutableListOf() }.add(value)
                }
            }
            fun one(key: String, fallback: String = "") = rows[key]?.firstOrNull() ?: fallback
            val env = rows["env"].orEmpty().mapNotNull { row ->
                val split = row.split('=', limit = 2)
                if (split.size == 2 && split[0].isNotBlank()) split[0] to split[1] else null
            }.toMap()
            return DyingLightProfile(
                status = one("status"),
                tested = one("tested"),
                orientation = one("orientation", "landscape"),
                requirements = one("requires").split(' ').filter(String::isNotBlank),
                environment = env,
            ).also {
                require(it.status in setOf("playable", "wip", "boots", "experimental")) {
                    "Estado de perfil desconocido: ${it.status}"
                }
                require(it.orientation in setOf("landscape", "any")) {
                    "Orientación de perfil no compatible: ${it.orientation}"
                }
            }
        }
    }
}
