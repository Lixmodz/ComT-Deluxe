package dev.nxnative.android;

import android.content.Context;

/** Small WAA bridge to the dump path recorded by Peanuts Native after a successful build/import. */
public final class WaaPeanutsGameBridge {
    private WaaPeanutsGameBridge() {}

    public static String gamePath(Context context, String titleId) {
        if (context == null || titleId == null) return null;
        for (Game game : Game.load(context)) {
            if (titleId.equalsIgnoreCase(game.titleId)) return game.gameDir;
        }
        return null;
    }
}
