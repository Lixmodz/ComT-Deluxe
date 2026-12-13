package dev.nxnative.android;

import android.content.Context;

/** Settings shared with Peanuts Native's game process and in-game panel. */
public final class WaaPeanutsSettingsBridge {
    private static final String TITLE_ID = "0100152000022000";
    private WaaPeanutsSettingsBridge() {}

    public static String resolution(Context context) { return Prefs.window(context); }
    public static void resolution(Context context, String value) { Prefs.window(context, value); }

    public static int fpsCap(Context context) { return Prefs.fpsCap(context, TITLE_ID); }
    public static void fpsCap(Context context, int value) { Prefs.fpsCap(context, TITLE_ID, value); }

    public static int graphicsMode(Context context) { return GameUpscaler.mode(context, TITLE_ID); }
    public static void graphicsMode(Context context, int value) { GameUpscaler.mode(context, TITLE_ID, value); }

    public static String[] graphicsModes() { return GameUpscaler.MODES.clone(); }
}
