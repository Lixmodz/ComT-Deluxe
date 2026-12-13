package dev.nxnative.android;

import android.app.Activity;
import android.content.Intent;

import dev.peanuts.ui.DriverActivity;
import dev.peanuts.ui.LibrarySettings;

/** Narrow WAA entry points into Peanuts Native's own resource-management screens and import flow. */
public final class WaaPeanutsResourcesBridge {
    private WaaPeanutsResourcesBridge() {}

    public static void openKeys(Activity activity) {
        LibrarySettings.pickKeys(activity);
    }

    public static void openFirmware(Activity activity) {
        try {
            Class<?> settings = Class.forName("dev.peanuts.ui.LibrarySettings");
            java.lang.reflect.Method picker = settings.getDeclaredMethod("pickFirmwareSource", Activity.class);
            picker.setAccessible(true);
            picker.invoke(null, activity);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Peanuts Native firmware picker is unavailable.", e);
        }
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
