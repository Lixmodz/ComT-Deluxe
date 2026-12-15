package com.lixmodz.comtdeluxe

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SparkingZeroProfileTest {
    private val profileText = """
        title_id\t010035F022078000
        name\tDRAGON BALL: Sparking! ZERO
        target_update\t2.0.76
        upstream_profile\tdm/games/010035F022078000
        upstream_android_profile\tmissing
        android_backend\tnot_ported
        android_host_library\tlibdmhost_010035F022078000.so
        status\twip
        android_runtime\tpending
        android_execution_validated\tfalse
    """.trimIndent().replace("\\t", "\t")

    @Test fun parsesSparkingProfileWithoutTreatingItAsPlayable() {
        val profile = SparkingZeroProfile.parse(profileText)
        assertEquals("010035F022078000", profile.titleId)
        assertEquals("2.0.76", profile.targetUpdate)
        assertFalse(profile.executionValidated)
        assertNotNull(profile.launchBlockReason(createTempDir()))
    }

    @Test fun onlyAllowsLaunchWhenBackendRuntimeAndLibraryArePresent() {
        val profile = SparkingZeroProfile.parse(profileText).copy(
            upstreamAndroidProfile = "present",
            androidBackend = "ready",
            status = "playable",
            androidRuntime = "ready",
            executionValidated = true
        )
        val nativeDir = createTempDir()
        assertNotNull(profile.launchBlockReason(nativeDir))
        File(nativeDir, profile.androidHostLibrary).writeBytes(byteArrayOf(1))
        assertNull(profile.launchBlockReason(nativeDir))
    }
}
