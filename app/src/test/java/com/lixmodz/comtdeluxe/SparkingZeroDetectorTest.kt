package com.lixmodz.comtdeluxe

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SparkingZeroDetectorTest {
    private fun fixture(): File = File(System.getProperty("java.io.tmpdir"), "spark-detect-${System.nanoTime()}").apply { mkdirs() }

    @Test fun detectsBaseByTitleIdInFilename() {
        val root = fixture()
        val base = File(root, "game [010035F022078000].nsp").apply { writeText("fixture") }
        val result = SparkingZeroDetector.detect(root)
        assertEquals(base, result?.base)
        assertNull(result?.update)
    }

    @Test fun detectsBaseAndUpdateUsingContentProbe() {
        val root = fixture()
        val base = File(root, "base.nsp").apply { writeText("fixture") }
        val update = File(root, "update.nsp").apply { writeText("fixture") }
        val result = SparkingZeroDetector.detect(root) { file ->
            when (file) {
                base -> listOf(SparkingZeroDetector.ContentRecord(0, "010035F022078000", "010035F022078000"))
                update -> listOf(SparkingZeroDetector.ContentRecord(1, "010035F022078000", "010035F022078000"))
                else -> emptyList()
            }
        }
        assertEquals(base, result?.base)
        assertEquals(update, result?.update)
    }

    @Test fun rejectsAmbiguousMultipleBases() {
        val root = fixture()
        File(root, "a [010035F022078000].nsp").writeText("fixture")
        File(root, "b [010035F022078000].xci").writeText("fixture")
        assertNull(SparkingZeroDetector.detect(root))
    }

    @Test fun ignoresUnknownGame() {
        val root = fixture()
        File(root, "other.nsp").writeText("fixture")
        assertNull(SparkingZeroDetector.detect(root))
    }
}
