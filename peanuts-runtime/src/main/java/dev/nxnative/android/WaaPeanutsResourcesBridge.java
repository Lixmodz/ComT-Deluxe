package dev.peanuts.ui;

import android.app.Activity;
import android.content.Intent;

/** Narrow WAA entry points into Peanuts Native's own resource-management screens and import flow. */
public final class WaaPeanutsResourcesBridge {
    private WaaPeanutsResourcesBridge() {}

    public static void openKeys(Activity activity) {
        LibrarySettings.pickKeys(activity);
    }

    public static void openFirmware(Activity activity) {
        LibrarySettings.pickFirmwareSource(activity);
    }

    public static void openDriver(Activity activity, String titleId, String gameName) {
        DriverActivity.openForGame(activity, titleId, gameName);
    }

    public static boolean onActivityResult(Activity activity, int requestCode, int resultCode, Intent data) {
        return LibrarySettings.result(activity, requestCode, resultCode, data);
    }

    public static void onResume(Activity activity) {
        LibrarySettings.resume(activity);
    }
}
