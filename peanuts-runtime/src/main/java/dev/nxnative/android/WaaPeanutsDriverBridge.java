package dev.nxnative.android;

import android.content.Context;
import android.net.Uri;

import java.io.IOException;

/** WAA-facing bridge for Peanuts Native's checked, app-private Vulkan driver installer. */
public final class WaaPeanutsDriverBridge {
    private WaaPeanutsDriverBridge() {}

    public static String installAndSelect(Context context, Uri archive, String titleId) throws IOException {
        if (context == null || archive == null || titleId == null || !titleId.matches("[0-9A-Fa-f]{16}")) {
            throw new IOException("Invalid Vulkan driver selection.");
        }
        GpuDriver.Info installed = GpuDriver.install(context, archive);
        GpuDriver.choice(context, titleId, installed.dir.getName());
        return installed.label();
    }

    public static void selectSystem(Context context, String titleId) {
        GpuDriver.choice(context, titleId, GpuDriver.SYSTEM);
    }
}
