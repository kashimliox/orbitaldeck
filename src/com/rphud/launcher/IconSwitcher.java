package com.rphud.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

/** Keeps the launcher icon in sync with the selected accent hue. */
public final class IconSwitcher {

    private static final String[] ALIASES = new String[12];
    private static final String BASE = "com.rphud.launcher.";
    private static final int[] BUCKETS = new int[12];

    static {
        for (int i = 0; i < 12; i++) {
            ALIASES[i] = BASE + "LauncherHue" + i;
            BUCKETS[i] = i * 30;
        }
    }

    private IconSwitcher() {
    }

    public static int bucket(float hue) {
        return (Math.round(hue / 30f) % 12 + 12) % 12;
    }

    /** Enable the alias matching the current hue, disable all other aliases. */
    public static void sync(Context c) {
        int active = bucket(Core.hue(c));
        PackageManager pm = c.getPackageManager();
        for (int i = 0; i < ALIASES.length; i++) {
            ComponentName cn = new ComponentName(c, ALIASES[i]);
            boolean enabled = (i == active);
            int wanted = enabled
                    ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    : PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
            try {
                pm.setComponentEnabledSetting(cn, wanted, PackageManager.DONT_KILL_APP);
            } catch (Exception ignored) {
            }
        }
    }
}
