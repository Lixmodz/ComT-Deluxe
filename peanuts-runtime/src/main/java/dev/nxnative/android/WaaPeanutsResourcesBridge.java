package dev.peanuts.ui;

import android.app.Activity;
import android.content.Intent;\n\nimport dev.peanuts.ui.DriverActivity;\nimport dev.peanuts.ui.LibrarySettings;

/** Narrow WAA entry points into Peanuts Native's own resource-management screens and import flow. */
public final class WaaPeanutsResourcesBridge {
    private WaaPeanutsResourcesBridge() {}

    public static void openKeys(Activity activity) {
        LibrarySettings.pickKeys(activity);
    }

    public static void openFirmware(Activity activity) {
        try {\n            Class<?> settings = Class.forName("dev.peanuts.ui.LibrarySettings");\n            java.lang.reflect.Method picker = settings.getDeclaredMethod("pickFirmwareSource", Activity.class);\n            picker.setAccessible(true);\n            picker.invoke(null, activity);\n        } catch (ReflectiveOperationException e) {\n            throw new IllegalStateException("Peanuts Native firmware picker is unavailable.", e);\n        }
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
