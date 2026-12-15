package com.lixmodz.comtdeluxe

/**
 * Metadata imported from the user-provided nx2ARM rolling profile bundle.
 *
 * The bundle documents Mac testing but contains no android.tsv for this title.
 * It is therefore metadata only, not a validated Android launch profile.
 */
data object SparkingZeroProfile {
    const val TITLE_ID = "010035F022078000"
    const val DISPLAY_NAME = "DRAGON BALL: Sparking! ZERO"
    const val UPSTREAM_GAME_VERSION = "2.0.76"
    const val PROFILE_SOURCE = "nx2arm-profiles-rolling-r1"
    const val PROFILE_SOURCE_COMMIT = "cedaee93d1736c6098d67eb9f846486ba6e2acb5"
    const val PROFILE_PATH = "profiles/nx2arm-rolling/$TITLE_ID"
    const val ANDROID_STATUS = "unsupported_unverified"
    const val ANDROID_PROFILE_PRESENT = false
    const val ANDROID_PLAYABILITY_CONFIRMED = false
}
