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
        String pc = value(record, "pc", "not recorded");
        String lr = value(record, "lr", "not recorded");
        String thread = value(record, "thread", "not recorded");
        String pid = value(record, "pid", "not recorded");
        String logName = value(record, "log", "not recorded");
        String technical = "Estado=" + state + " · PID=" + pid + " · hilo=" + thread
                + " · señal=" + signal + " · dirección=" + fault + " · PC=" + pc + " · LR=" + lr
                + " · código host=" + returnCode + " · Android reason=" + end.reason
                + " · Android status=" + end.status
                + (end.desc == null || end.desc.isEmpty() ? "" : " · " + end.desc)
                + " · log=" + logName;
        File log = ExitWatch.logOf(context, record);
        String tail = importantLines(ExitWatch.tail(log, 32 * 1024));
        if (tail.isEmpty()) tail = "No se encontraron líneas de diagnóstico en el registro.";
        return new String[] { name, end.why, technical, tail };
    }

    /** Marks the displayed exit notice so the same run is not reported on every return to WAA. */
    public static void markShown(Context context) {
        if (context != null) ExitWatch.shown(context);
    }

    private static String importantLines(String log) {
        if (log == null || log.isEmpty()) return "";
        StringBuilder out = new StringBuilder();
        String[] lines = log.split("\n");
        for (String line : lines) {
            String lower = line.toLowerCase(java.util.Locale.ROOT);
            if (line.contains("[dm] CRASH") || line.contains("[dm] fault:")
                    || line.contains("[dm] bt:") || line.contains("[RED]")
                    || lower.contains("vkqueuepresentkhr") || lower.contains("vkacquirenextimagekhr")
                    || lower.contains("surface on window") || lower.contains("present thread did not")
                    || lower.contains("anativewindow") || lower.contains("vk-present")) {
                if (out.length() > 0) out.append('\n');
                out.append(line);
                if (out.length() >= 5200) break;
            }
        }
        return out.toString();
    }

    private static String value(Map<String, String> values, String key, String fallback) {
        String value = values.get(key);
        return value == null || value.isEmpty() ? fallback : value;
    }
}
