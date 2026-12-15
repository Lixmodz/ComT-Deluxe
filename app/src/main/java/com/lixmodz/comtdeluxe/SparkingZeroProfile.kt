package com.lixmodz.comtdeluxe

/**
 * nx2ARM metadata for DRAGON BALL: Sparking! ZERO.
 *
 * The pinned upstream revision has a game profile and Mac test notes, but no
 * Android profile (android.tsv). This descriptor deliberately does not claim
 * Android playability or supply unverified Android tuning values.
 */
data object SparkingZeroProfile {
    const val TITLE_ID = "010035F022078000"
    const val DISPLAY_NAME = "DRAGON BALL: Sparking! ZERO"
    const val UPSTREAM_GAME_VERSION = "2.0.76"
    const val NX2ARM_PROFILE_PATH = "nxnative/dm/games/$TITLE_ID"
    const val ANDROID_STATUS = "experimental_unverified"
    const val ANDROID_PROFILE_PRESENT = false
    const val ANDROID_PLAYABILITY_CONFIRMED = false
}
