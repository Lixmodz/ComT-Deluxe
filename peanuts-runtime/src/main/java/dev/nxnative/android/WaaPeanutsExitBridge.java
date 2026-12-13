package dev.nxnative.android;

import android.content.Context;

import java.io.File;
import java.util.Map;

/** Public WAA-facing adapter for Peanuts Native's existing per-run exit record. */
public final class WaaPeanutsExitBridge {
    private WaaPeanutsExitBridge() {}

    /**
     * Returns [title, cause, technical summary, log tail] for an unreported ended run.
     * The source of truth remains ExitWatch/ExitNotice and last-exit.txt.
     */
    public static String[] pending(Context context) {
        if (context == null) return null;
        Map<String, String> record = ExitWatch.read(context);
        ExitWatch.End end = ExitWatch.end(context, record, false);
        if (end == null) return null;

        String name = value(record, "name", "Mario Kart 8 Deluxe");
        String state = value(record, "state", "unknown");
        String signal = value(record, "sig", "not recorded");
        String fault = value(record, "addr", "not recorded");
        String returnCode = value(record, "rc", "not recorded");
        String pid = value(record, "pid", "not recorded");
        String logName = value(record, "log", "not recorded");
        String technical = "Estado=" + state + " · PID=" + pid + " · señal=" + signal
                + " · dirección=" + fault + " · código host=" + returnCode
                + " · Android reason=" + end.reason + " · Android status=" + end.status
                + (end.desc == null || end.desc.isEmpty() ? "" : " · " + end.desc)
                + " · log=" + logName;
        File log = ExitWatch.logOf(context, record);
        String tail = ExitWatch.tail(log, 8192);
        if (tail.length() > 2800) tail = tail.substring(tail.length() - 2800);
        if (tail.isEmpty()) tail = "No se encontró el registro de ejecución.";
        return new String[] { name, end.why, technical, tail };
    }

    /** Marks the displayed exit notice so the same run is not reported on every return to WAA. */
    public static void markShown(Context context) {
        if (context != null) ExitWatch.shown(context);
    }

    private static String value(Map<String, String> values, String key, String fallback) {
        String value = values.get(key);
        return value == null || value.isEmpty() ? fallback : value;
    }
}
