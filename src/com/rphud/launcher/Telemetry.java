package com.rphud.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.Locale;

/**
 * Real device telemetry for the HUD readouts.
 *
 * Everything here is readable by an ordinary application: battery state through
 * BatteryManager, CPU load from /proc/stat, memory from /proc/meminfo. SoC
 * thermal zones under /sys/class/thermal are frequently unreadable for
 * unprivileged apps, so the battery temperature is used instead and the source
 * is reported alongside it.
 */
public final class Telemetry {

    public static final class Snapshot {
        public int batteryLevel = -1;      // 0..100
        public boolean charging = false;
        public float batteryTempC = Float.NaN;
        public int cpuLoad = -1;           // 0..100
        public int memUsedPct = -1;        // 0..100
        public long uptimeSec = -1;
    }

    private static final Snapshot cache = new Snapshot();
    private static long lastCpuTotal = -1;
    private static long lastCpuIdle = -1;

    private Telemetry() {
    }

    public static Snapshot read(Context c) {
        readBattery(c);
        readCpu();
        if (cache.cpuLoad < 0) {
            // the first sample only establishes a baseline; take a second one so the
            // first frame already shows a number
            try {
                Thread.sleep(120);
            } catch (InterruptedException ignored) {
            }
            readCpu();
        }
        readMemory();
        cache.uptimeSec = android.os.SystemClock.elapsedRealtime() / 1000L;
        return cache;
    }

    private static void readBattery(Context c) {
        try {
            BatteryManager bm = (BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
            if (bm != null) {
                int level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                if (level >= 0 && level <= 100) cache.batteryLevel = level;
            }
            Intent status = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (status != null) {
                int plugged = status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
                cache.charging = plugged != 0;
                int temp = status.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
                if (temp != Integer.MIN_VALUE && temp > -500 && temp < 1000) {
                    cache.batteryTempC = temp / 10f;
                }
                int lvl = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                if (lvl >= 0 && scale > 0) {
                    cache.batteryLevel = Math.round(lvl * 100f / scale);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void readCpu() {
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/stat"))) {
            String line = r.readLine();
            if (line == null || !line.startsWith("cpu ")) return;
            String[] parts = line.trim().split("\\s+");
            long total = 0;
            for (int i = 1; i < parts.length && i <= 8; i++) {
                total += Long.parseLong(parts[i]);
            }
            long idle = Long.parseLong(parts[4]) + Long.parseLong(parts[5]);
            if (lastCpuTotal > 0 && total > lastCpuTotal) {
                long dTotal = total - lastCpuTotal;
                long dIdle = idle - lastCpuIdle;
                cache.cpuLoad = (int) Math.max(0, Math.min(100,
                        Math.round(100.0 * (dTotal - dIdle) / (double) dTotal)));
            }
            lastCpuTotal = total;
            lastCpuIdle = idle;
        } catch (Exception ignored) {
        }
    }

    private static void readMemory() {
        long total = 0, available = 0;
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/meminfo"))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.startsWith("MemTotal:")) {
                    total = parseKb(line);
                } else if (line.startsWith("MemAvailable:")) {
                    available = parseKb(line);
                    break;
                }
            }
        } catch (Exception ignored) {
        }
        if (total > 0 && available > 0) {
            cache.memUsedPct = (int) Math.round(100.0 * (total - available) / total);
        }
    }

    private static long parseKb(String line) {
        String[] parts = line.trim().split("\\s+");
        return parts.length >= 2 ? Long.parseLong(parts[1]) : 0;
    }

    // ---------------- formatting helpers ----------------

    public static String temp(Context c) {
        if (Float.isNaN(cache.batteryTempC)) return "--";
        return String.format(Locale.US, "%.1f C", cache.batteryTempC);
    }

    public static String battery(Context c) {
        if (cache.batteryLevel < 0) return "--";
        return cache.batteryLevel + "%";
    }

    public static String cpu(Context c) {
        if (cache.cpuLoad < 0) return "--";
        return cache.cpuLoad + "%";
    }

    public static String memory(Context c) {
        if (cache.memUsedPct < 0) return "--";
        return cache.memUsedPct + "%";
    }

    public static String chargingLabel(Context c) {
        return c.getString(cache.charging ? R.string.tel_charging : R.string.tel_on_battery);
    }

    public static String deviceName() {
        String model = Build.MODEL == null ? "" : Build.MODEL.trim();
        return model.isEmpty() ? "ANDROID" : model.toUpperCase(Locale.US);
    }
}
