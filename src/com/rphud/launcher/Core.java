package com.rphud.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** App repository, icon cache and persisted layout. */
public final class Core {

    public static final String PREFS = "hud_launcher";
    public static final String KEY_LAYOUT = "layout_v1";

    private Core() {
    }

    // ---------------- app model ----------------

    public static class App {
        public final String pkg;
        public final String label;
        public Bitmap icon;

        App(String pkg, String label) {
            this.pkg = pkg;
            this.label = label;
        }
    }

    private static List<App> apps;
    private static final Map<String, Bitmap> icons = new HashMap<>();
    private static final Map<String, Bitmap> monoIcons = new HashMap<>();

    public static void invalidate() {
        apps = null;
        icons.clear();
        monoIcons.clear();
        folderCache.clear();
    }

    /** HUD icon treatment: monochrome cyan line-art instead of the original artwork. */
    public static boolean hudIcons(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean("hud_icons", true);
    }

    public static void setHudIcons(Context c, boolean on) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean("hud_icons", on).apply();
    }

    /** Icon as displayed by the launcher (HUD style when enabled). */
    public static Bitmap displayIcon(Context c, String pkg, int sizePx) {
        return hudIcons(c) ? iconMono(c, pkg, sizePx) : icon(c, pkg, sizePx);
    }

    /** Real icon converted to a monochrome glyph tinted with the current accent. */
    public static Bitmap iconMono(Context c, String pkg, int sizePx) {
        Palette pal = palette(c);
        String key = "m:" + pkg + "@" + sizePx + "#" + Math.round(pal.hue);
        Bitmap cached = monoIcons.get(key);
        if (cached != null) return cached;
        Bitmap src = icon(c, pkg, sizePx);
        if (src == null) return null;
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(),
                Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(0f);
        ColorMatrix tint = new ColorMatrix();
        tint.setScale(((pal.accent >> 16) & 0xFF) / 255f,
                ((pal.accent >> 8) & 0xFF) / 255f,
                (pal.accent & 0xFF) / 255f, 1f);
        cm.postConcat(tint);
        // lift the blacks slightly so the glyph stays readable on the dark panel
        ColorMatrix lift = new ColorMatrix(new float[]{
                1f, 0f, 0f, 0f, 8f,
                0f, 1f, 0f, 0f, 14f,
                0f, 0f, 1f, 0f, 18f,
                0f, 0f, 0f, 0.96f, 0f
        });
        cm.postConcat(lift);
        p.setColorFilter(new ColorMatrixColorFilter(cm));
        canvas.drawBitmap(src, 0, 0, p);
        monoIcons.put(key, out);
        return out;
    }

    public static List<App> apps(Context c) {
        if (apps != null) return apps;
        List<App> out = new ArrayList<>();
        PackageManager pm = c.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved;
        try {
            resolved = pm.queryIntentActivities(main, 0);
        } catch (Exception e) {
            apps = out;
            return out;
        }
        Set<String> seen = new HashSet<>();
        for (ResolveInfo ri : resolved) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(c.getPackageName())) continue;
            if (!seen.add(pkg)) continue;
            String label = pkg;
            if (ri.activityInfo.applicationInfo != null) {
                CharSequence cs = pm.getApplicationLabel(ri.activityInfo.applicationInfo);
                if (cs != null) label = cs.toString();
            }
            out.add(new App(pkg, label));
        }
        Collections.sort(out, new Comparator<App>() {
            @Override
            public int compare(App a, App b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        apps = out;
        return out;
    }

    public static App find(Context c, String pkg) {
        for (App a : apps(c)) if (a.pkg.equals(pkg)) return a;
        return null;
    }

    public static Bitmap icon(Context c, String pkg, int sizePx) {
        String key = pkg + "@" + sizePx;
        Bitmap cached = icons.get(key);
        if (cached != null) return cached;
        try {
            PackageManager pm = c.getPackageManager();
            Drawable d = pm.getApplicationIcon(pkg);
            Bitmap bmp = Bitmap.createBitmap(Math.max(1, sizePx), Math.max(1, sizePx),
                    Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            d.setBounds(0, 0, sizePx, sizePx);
            d.draw(canvas);
            icons.put(key, bmp);
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    public static void launch(Context c, String pkg) {
        try {
            Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Exception ignored) {
        }
    }

    public static boolean isEmulator(String pkg) {
        String p = pkg.toLowerCase(Locale.US);
        String[] hints = {
                "retroarch", "dolphin", "ppsspp", "duckstation", "citra", "aether",
                "mupen", "scummvm", "flycast", "openbor", "easyrpg", "eden",
                "yuzu", "ryujinx", "skyline", "vita3k", "melonds", "desmume",
                "pcsx", "reicast", "redream", "emulator", "epsxe", "mame",
                "mednafen", "snes9x", "myboy", "winlator"
        };
        for (String h : hints) if (p.contains(h)) return true;
        return p.equals("is.xyz.omw_nightly") || p.equals("is.xyz.vcmi");
    }

    // ---------------- theme palette ----------------

    public static final int DEFAULT_HUE = 190; // cyan

    public static float hue(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getFloat("hue", DEFAULT_HUE);
    }

    public static void setHue(Context c, float h) {
        float v = ((h % 360f) + 360f) % 360f;
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putFloat("hue", v).apply();
        monoIcons.clear();   // the tinted icon cache depends on the accent colour
    }

    /** Colours derived from a single hue so the whole deck shifts together. */
    public static class Palette {
        public final float hue;
        public final int accent;      // primary HUD stroke / bright text
        public final int accentSoft;  // pale highlight
        public final int secondary;   // warm counter-accent
        public final int muted;       // secondary text
        public final int glow;        // horizon / halo tint
        public final int panelTop;    // background gradient top
        public final int panelMid;    // background gradient middle

        Palette(float hue) {
            this.hue = hue;
            this.accent = hsv(hue, 0.62f, 1.00f);
            this.accentSoft = hsv(hue, 0.22f, 1.00f);
            this.secondary = hsv((hue + 42f) % 360f, 0.72f, 1.00f);
            this.muted = hsv(hue, 0.32f, 0.52f);
            this.glow = hsv(hue, 0.78f, 0.62f);
            this.panelTop = hsv(hue, 0.62f, 0.06f);
            this.panelMid = hsv(hue, 0.68f, 0.16f);
        }

        public int accentAlpha(float a) {
            return withAlpha(accent, a);
        }

        public int secondaryAlpha(float a) {
            return withAlpha(secondary, a);
        }
    }

    private static final java.util.Map<Float, Palette> paletteCache = new HashMap<>();

    public static Palette palette(Context c) {
        float h = hue(c);
        Palette p = paletteCache.get(h);
        if (p == null) {
            p = new Palette(h);
            paletteCache.put(h, p);
        }
        return p;
    }

    public static int withAlpha(int color, float a) {
        int alpha = (int) (Math.max(0f, Math.min(1f, a)) * 255f);
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    private static int hsv(float h, float s, float v) {
        int c = android.graphics.Color.HSVToColor(new float[]{h, s, v});
        return 0xFF000000 | (c & 0x00FFFFFF);
    }

    // ---------------- layout model ----------------

    public static class Slot {
        public String type = "empty";  // app | folder | power | empty
        public String value = "";

        public Slot() {
        }

        public Slot(String type, String value) {
            this.type = type;
            this.value = value;
        }

        public static Slot app(String pkg) {
            return new Slot("app", pkg);
        }

        public static Slot folder(String id) {
            return new Slot("folder", id);
        }

        public static Slot power() {
            return new Slot("power", "");
        }

        public static Slot empty() {
            return new Slot();
        }

        public boolean isEmpty() {
            // only a truly empty slot counts: "power" carries no value but is a real tile
            return "empty".equals(type) || type == null || type.isEmpty();
        }
    }

    public static class Layout {
        public int cols = 4;
        public int rows = 2;
        public boolean labels = true;
        public boolean showFolders = true;
        public final List<List<Slot>> pages = new ArrayList<>();
        public final List<Slot> dock = new ArrayList<>();
        public final Map<String, List<String>> folders = new HashMap<>();
    }

    private static final Map<String, List<App>> folderCache = new HashMap<>();

    public static Layout defaults(Context c) {
        Layout l = new Layout();
        List<Slot> page0 = new ArrayList<>();
        page0.add(Slot.app("com.droiddeck.launcher"));
        page0.add(Slot.app("com.valvesoftware.steamlink"));
        page0.add(Slot.folder("emu"));
        page0.add(Slot.app("com.mixplorer.beta"));
        page0.add(Slot.app("com.quark.browser"));
        page0.add(Slot.folder("soft"));
        page0.add(Slot.app("com.android.settings"));
        page0.add(Slot.power());
        l.pages.add(page0);

        l.dock.add(Slot.app("com.droiddeck.launcher"));
        l.dock.add(Slot.app("com.mixplorer.beta"));
        l.dock.add(Slot.app("com.quark.browser"));
        l.dock.add(Slot.app("com.android.settings"));

        List<String> emu = new ArrayList<>();
        List<String> soft = new ArrayList<>();
        for (App a : apps(c)) {
            if (isEmulator(a.pkg)) emu.add(a.pkg);
            else if (!isCore(a.pkg)) soft.add(a.pkg);
        }
        l.folders.put("emu", emu);
        l.folders.put("soft", soft);

        // page 2 = emulator apps, page 3 = other apps
        l.pages.add(slotsOf(emu, pageSize(l)));
        l.pages.add(slotsOf(soft, pageSize(l)));
        return l;
    }

    private static List<Slot> slotsOf(List<String> pkgs, int max) {
        List<Slot> slots = new ArrayList<>();
        Set<String> used = new HashSet<>();
        for (String p : pkgs) {
            if (slots.size() >= max) break;
            if (used.add(p)) slots.add(Slot.app(p));
        }
        return slots;
    }

    private static boolean isCore(String pkg) {
        return pkg.equals("com.android.settings") || pkg.equals("com.droiddeck.launcher")
                || pkg.equals("com.valvesoftware.steamlink")
                || pkg.equals("com.quark.browser") || pkg.equals("com.mixplorer.beta");
    }

    public static int pageSize(Layout l) {
        return Math.max(1, l.cols * l.rows);
    }

    public static Layout load(Context c) {
        SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_LAYOUT, null);
        if (raw == null) {
            Layout l = defaults(c);
            save(c, l);
            return l;
        }
        try {
            return fromJson(new JSONObject(raw));
        } catch (Exception e) {
            return defaults(c);
        }
    }

    public static void save(Context c, Layout l) {
        SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit().putString(KEY_LAYOUT, toJson(l).toString()).apply();
        folderCache.clear();
    }

    public static Layout fromJson(JSONObject o) throws JSONException {
        Layout l = new Layout();
        l.cols = o.optInt("cols", 4);
        l.rows = o.optInt("rows", 2);
        l.labels = o.optBoolean("labels", true);
        JSONArray pages = o.optJSONArray("pages");
        if (pages != null) {
            for (int i = 0; i < pages.length(); i++) {
                JSONArray arr = pages.getJSONArray(i);
                List<Slot> slots = new ArrayList<>();
                for (int j = 0; j < arr.length(); j++) slots.add(slotFrom(arr.getJSONObject(j)));
                l.pages.add(slots);
            }
        }
        JSONArray dock = o.optJSONArray("dock");
        if (dock != null) {
            for (int i = 0; i < dock.length(); i++) l.dock.add(slotFrom(dock.getJSONObject(i)));
        }
        JSONObject folders = o.optJSONObject("folders");
        if (folders != null) {
            java.util.Iterator<String> it = folders.keys();
            while (it.hasNext()) {
                String key = it.next();
                JSONArray arr = folders.optJSONArray(key);
                List<String> items = new ArrayList<>();
                if (arr != null) for (int i = 0; i < arr.length(); i++) items.add(arr.getString(i));
                l.folders.put(key, items);
            }
        }
        while (l.pages.size() < 1) l.pages.add(new ArrayList<Slot>());
        return l;
    }

    private static Slot slotFrom(JSONObject s) {
        Slot slot = new Slot();
        slot.type = s.optString("t", "empty");
        slot.value = s.optString("v", "");
        return slot;
    }

    public static JSONObject toJson(Layout l) {
        try {
            JSONObject o = new JSONObject();
            o.put("cols", l.cols);
            o.put("rows", l.rows);
            o.put("labels", l.labels);
            JSONArray pages = new JSONArray();
            for (List<Slot> slots : l.pages) {
                JSONArray arr = new JSONArray();
                for (Slot s : slots) arr.put(slotJson(s));
                pages.put(arr);
            }
            o.put("pages", pages);
            JSONArray dock = new JSONArray();
            for (Slot s : l.dock) dock.put(slotJson(s));
            o.put("dock", dock);
            JSONObject folders = new JSONObject();
            for (Map.Entry<String, List<String>> e : l.folders.entrySet()) {
                JSONArray arr = new JSONArray();
                for (String p : e.getValue()) arr.put(p);
                folders.put(e.getKey(), arr);
            }
            o.put("folders", folders);
            return o;
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    private static JSONObject slotJson(Slot s) {
        JSONObject o = new JSONObject();
        try {
            o.put("t", s.type);
            o.put("v", s.value);
        } catch (JSONException ignored) {
        }
        return o;
    }

    // ---------------- folders ----------------

    public static List<App> folderApps(Context c, Layout l, String folderId) {
        List<App> cached = folderCache.get(folderId);
        if (cached != null) return cached;
        List<App> out = new ArrayList<>();
        List<String> pkgs = l.folders.get(folderId);
        if (pkgs != null) {
            for (String p : pkgs) {
                App a = find(c, p);
                if (a != null) out.add(a);
            }
        }
        folderCache.put(folderId, out);
        return out;
    }

    public static void setFolderApps(Context c, Layout l, String folderId, List<String> pkgs) {
        l.folders.put(folderId, new ArrayList<>(pkgs));
        folderCache.clear();
        save(c, l);
    }

    /** Add newly installed apps into folders; called on resume. */
    public static void syncInstalled(Context c, Layout l) {
        List<String> emu = l.folders.get("emu");
        List<String> soft = l.folders.get("soft");
        if (emu == null) emu = new ArrayList<>();
        if (soft == null) soft = new ArrayList<>();
        Set<String> placed = new HashSet<>();
        placed.addAll(emu);
        placed.addAll(soft);
        for (Slot s : l.dock) if ("app".equals(s.type)) placed.add(s.value);
        for (List<Slot> page : l.pages) {
            for (Slot s : page) if ("app".equals(s.type)) placed.add(s.value);
        }
        boolean changed = false;
        for (App a : apps(c)) {
            if (placed.contains(a.pkg) || isCore(a.pkg)) continue;
            if (isEmulator(a.pkg)) {
                if (!emu.contains(a.pkg)) {
                    emu.add(a.pkg);
                    changed = true;
                }
            } else if (!soft.contains(a.pkg)) {
                soft.add(a.pkg);
                changed = true;
            }
        }
        if (changed) {
            l.folders.put("emu", emu);
            l.folders.put("soft", soft);
            folderCache.clear();
            save(c, l);
        }
        syncPages(l);
    }

    /** Keep page 2/3 topped up from the folder lists (fill only empty slots). */
    public static void syncPages(Layout l) {
        topUp(l, 1, l.folders.get("emu"));
        topUp(l, 2, l.folders.get("soft"));
    }

    private static void topUp(Layout l, int pageIndex, List<String> pkgs) {
        if (pkgs == null) return;
        while (l.pages.size() <= pageIndex) l.pages.add(new ArrayList<Slot>());
        List<Slot> page = l.pages.get(pageIndex);
        Set<String> present = new HashSet<>();
        for (Slot s : page) if ("app".equals(s.type)) present.add(s.value);
        for (String p : pkgs) {
            if (present.contains(p)) continue;
            int free = -1;
            for (int i = 0; i < page.size(); i++) {
                if (page.get(i).isEmpty()) {
                    free = i;
                    break;
                }
            }
            if (free < 0) {
                if (page.size() >= pageSize(l)) continue;
                free = page.size();
                page.add(Slot.empty());
            }
            page.set(free, Slot.app(p));
            present.add(p);
        }
    }
}
