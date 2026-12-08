package com.rphud.launcher;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.os.LocaleList;

import java.util.Locale;

/**
 * Interface language.
 *
 * The launcher substitutes the activity's resources with a locale-specific
 * configuration, which works without AppCompat and survives without recreating
 * the whole process.
 */
public final class Lang {

    public static final String SYSTEM = "system";
    private static final String PREF_KEY = "lang";

    private Lang() {
    }

    public static String tag(Context c) {
        SharedPreferences sp = c.getSharedPreferences(Core.PREFS, Context.MODE_PRIVATE);
        return sp.getString(PREF_KEY, SYSTEM);
    }

    public static void setTag(Context c, String tag) {
        c.getSharedPreferences(Core.PREFS, Context.MODE_PRIVATE)
                .edit().putString(PREF_KEY, tag).apply();
    }

    public static Locale locale(Context c) {
        String tag = tag(c);
        if (SYSTEM.equals(tag) || tag.isEmpty()) {
            return Locale.getDefault();
        }
        String[] parts = tag.split("[-_]");
        if (parts.length >= 2) {
            return new Locale(parts[0], parts[1]);
        }
        return new Locale(tag);
    }

    public static String displayName(Context c) {
        String tag = tag(c);
        if (SYSTEM.equals(tag) || tag.isEmpty()) {
            return c.getString(R.string.lang_system);
        }
        if (tag.startsWith("zh")) return c.getString(R.string.lang_zh);
        return c.getString(R.string.lang_en);
    }

    /** Wrap a base context so this activity resolves resources in the chosen locale. */
    public static Context wrap(Context base) {
        Locale locale = locale(base);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        if (Build.VERSION.SDK_INT >= 24) {
            config.setLocale(locale);
            config.setLocales(new LocaleList(locale));
        } else {
            config.locale = locale;
        }
        return base.createConfigurationContext(config);
    }

    /** Apply the chosen locale to this activity's resources before inflating. */
    public static void apply(Activity activity) {
        Locale locale = locale(activity);
        Resources res = activity.getResources();
        Configuration config = new Configuration(res.getConfiguration());
        if (Build.VERSION.SDK_INT >= 24) {
            config.setLocale(locale);
            config.setLocales(new LocaleList(locale));
        } else {
            config.locale = locale;
        }
        res.updateConfiguration(config, res.getDisplayMetrics());
    }
}
