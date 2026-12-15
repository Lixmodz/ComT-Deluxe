package com.lixmodz.comtdeluxe

import java.io.File

/**
 * Read-only game identification for DRAGON BALL: Sparking! ZERO.
 * This does not decrypt, extract, or build game content.
 */
object SparkingZeroDetector {
    const val TITLE_ID = "010035F022078000"
    private val UPDATE_TITLE_IDS = setOf(TITLE_ID, "010035F022078800")
    private val CONTAINER_EXTENSIONS = setOf("nsp", "xci", "nsz", "xcz")

    data class ContentRecord(val kind: Int, val titleId: String, val appId: String)
    data class Inputs(val base: File, val update: File?)

    fun detect(folder: File, probe: (File) -> List<ContentRecord> = { emptyList() }): Inputs? {
        val files = folder.walkTopDown().filter {
            it.isFile && it.extension.lowercase() in CONTAINER_EXTENSIONS
        }.toList()
        if (files.isEmpty()) return null

        fun filenameId(file: File): String? =
            Regex("\\[([0-9A-Fa-f]{16})\\]").find(file.name)?.groupValues?.get(1)?.uppercase()

        val records = files.associateWith { file -> runCatching { probe(file) }.getOrDefault(emptyList()) }
        fun isBase(file: File): Boolean =
            filenameId(file) == TITLE_ID || records[file].orEmpty().any {
                it.kind == 0 && (it.titleId == TITLE_ID || it.appId == TITLE_ID)
            }
        fun isUpdate(file: File): Boolean =
            filenameId(file) == "010035F022078800" || records[file].orEmpty().any {
                it.kind == 1 && (it.titleId in UPDATE_TITLE_IDS || it.appId == TITLE_ID)
            }

        val bases = files.filter(::isBase)
        val updates = files.filter(::isUpdate)
        if (bases.size != 1 || updates.size > 1) return null
        val base = bases.single()
        val update = updates.singleOrNull()?.takeIf { it != base }
        if (files.any { it != base && it != update }) return null
        return Inputs(base, update)
    }
}
