package com.lixmodz.comtdeluxe

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeanutsNativeArtifactValidatorTest {
    private fun fixture(simulated: Boolean = false): Pair<File, File> {
        val root = File(System.getProperty("java.io.tmpdir"), "waa-peanuts-test-${System.nanoTime()}").apply { check(mkdirs()) }
        val pack = File(root, "pack").apply { mkdirs() }
        val libs = File(root, "lib").apply { mkdirs() }
        File(pack, "main.patched.bin").writeText("rewritten")
        File(pack, "main.android.key").writeText("verified-key")
        File(pack, "shaders/v-test").apply { mkdirs() }
        File(pack, "shaders/v-test/dmsh_vk.lib").writeText("shader-library")
        File(pack, "pack.tsv").writeText(
            buildString {
                append("format\t1\n")
                append("target\tandroid\n")
                append("title_id\t0100152000022000\n")
                append("modules\tmain\n")
                append("build\tmain=1507328\n")
                if (simulated) append("simulated\t1\n")
            }
        )
        File(libs, "libnxhost_0100152000022000.so").writeText("host")
        File(libs, "libnxlaunch_0100152000022000.so").writeText("jni")
        File(libs, "libnximport.so").writeText("importer")
        File(libs, "libnxadreno.so").writeText("driver-loader")
        File(libs, "libhook_impl.so").writeText("driver-hook")
        File(libs, "libmain_hook.so").writeText("driver-main-hook")
        return pack to libs
    }

    @Test fun acceptsOnlyCompleteNativePackAndHost() {
        val (pack, libs) = fixture()
        assertTrue(PeanutsNativeArtifactValidator.validate(pack, libs).ready)
    }

    @Test fun rejectsSimulatedPack() {
        val (pack, libs) = fixture(simulated = true)
        assertFalse(PeanutsNativeArtifactValidator.validate(pack, libs).ready)
    }

    @Test fun rejectsPackWithoutArm64Host() {
        val (pack, libs) = fixture()
        File(libs, "libnxhost_0100152000022000.so").delete()
        File(libs, "libnxhost.so").delete()
        assertFalse(PeanutsNativeArtifactValidator.validate(pack, libs).ready)
    }

    @Test fun rejectsPackWithoutImporterLibrary() {
        val (pack, libs) = fixture()
        File(libs, "libnximport.so").delete()
        assertFalse(PeanutsNativeArtifactValidator.validate(pack, libs).ready)
    }
}
