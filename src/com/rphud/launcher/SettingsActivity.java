package com.rphud.launcher;

import android.app.AlertDialog;
import android.app.ListActivity;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Launcher settings: grid, labels, folder membership, reset. */
public class SettingsActivity extends ListActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    private static final int ROOT = 0;
    private static final int FOLDER_PICK = 1;
    private int mode = ROOT;
    private String folderId = "emu";

    private final List<String> rows = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private Core.Layout layout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        layout = Core.load(this);
        adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, rows) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                tv.setTextColor(Color.parseColor("#E0FAFF"));
                tv.setBackgroundColor(Color.parseColor("#061820"));
                tv.setPadding(36, 26, 36, 26);
                return tv;
            }
        };
        setListAdapter(adapter);
        rebuild();
    }

    private void rebuild() {
        rows.clear();
        if (mode == ROOT) {
            rows.add(getString(R.string.set_grid, layout.cols, layout.rows));
            rows.add(getString(R.string.set_labels, getString(layout.labels ? R.string.set_on : R.string.set_off)));
            rows.add(getString(R.string.set_icons, getString(Core.hudIcons(this) ? R.string.set_on : R.string.set_off)));
            rows.add(getString(R.string.set_hue, Math.round(Core.hue(this))));
            rows.add(getString(R.string.set_folder, getString(R.string.set_emulators), count("emu")));
            rows.add(getString(R.string.set_folder, getString(R.string.set_software), count("soft")));
            rows.add(getString(R.string.set_edit_emu));
            rows.add(getString(R.string.set_edit_soft));
            rows.add(getString(R.string.set_refresh));
            rows.add(getString(R.string.set_language, Lang.displayName(this)));
            rows.add(getString(R.string.set_reset));
        } else {
            rows.add(getString(R.string.set_pick_hint, getString("emu".equals(folderId) ? R.string.folder_emulators : R.string.folder_software)));
            List<String> current = layout.folders.get(folderId);
            if (current == null) current = new ArrayList<>();
            for (Core.App a : Core.apps(this)) {
                rows.add((current.contains(a.pkg) ? "[x] " : "[ ] ") + a.label + "\n" + a.pkg);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private int count(String id) {
        List<String> l = layout.folders.get(id);
        return l == null ? 0 : l.size();
    }

    @Override
    protected void onListItemClick(ListView l, View v, int position, long id) {
        android.util.Log.i("HudSet", "click pos=" + position + " mode=" + mode);
        if (mode == FOLDER_PICK) {
            String row = rows.get(position);
            if (row.startsWith("Tap to add")) return;
            String pkg = row.substring(row.indexOf('\n') + 1).trim();
            List<String> cur = layout.folders.get(folderId);
            if (cur == null) {
                cur = new ArrayList<>();
                layout.folders.put(folderId, cur);
            }
            if (cur.contains(pkg)) cur.remove(pkg);
            else cur.add(pkg);
            Core.setFolderApps(this, layout, folderId, cur);
            layout = Core.load(this);
            rebuild();
            return;
        }

        switch (position) {
            case 0:
                cycleGrid();
                break;
            case 1:
                layout.labels = !layout.labels;
                Core.save(this, layout);
                rebuild();
                break;
            case 2:
                Core.setHudIcons(this, !Core.hudIcons(this));
                Core.invalidate();
                rebuild();
                break;
            case 3:
                showHuePicker();
                break;
            case 6:
                mode = FOLDER_PICK;
                folderId = "emu";
                rebuild();
                break;
            case 7:
                mode = FOLDER_PICK;
                folderId = "soft";
                rebuild();
                break;
            case 8:
                Core.invalidate();
                rebuild();
                break;
            case 9:
                showLanguagePicker();
                break;
            case 10:
                new AlertDialog.Builder(this)
                        .setTitle(R.string.dlg_reset_title)
                        .setMessage(R.string.dlg_reset_msg)
                        .setPositiveButton(R.string.dlg_reset_ok, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int which) {
                                Core.Layout def = Core.defaults(SettingsActivity.this);
                                Core.save(SettingsActivity.this, def);
                                layout = Core.load(SettingsActivity.this);
                                rebuild();
                            }
                        })
                        .setNegativeButton(R.string.dlg_cancel, null)
                        .show();
                break;
            default:
                break;
        }
    }

    /** System / English / 简体中文, applied immediately by recreating the activity. */
    private void showLanguagePicker() {
        final String[] tags = {Lang.SYSTEM, "en", "zh-CN"};
        final String[] names = new String[]{
                getString(R.string.lang_system),
                getString(R.string.lang_en),
                getString(R.string.lang_zh)
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.lang_title)
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        Lang.setTag(SettingsActivity.this, tags[which]);
                        Toast.makeText(SettingsActivity.this,
                                R.string.lang_restart, Toast.LENGTH_SHORT).show();
                        recreate();
                    }
                })
                .show();
    }

    /** Spectrum slider: drag to shift the entire HUD palette live. */
    private void showHuePicker() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 32, 48, 16);
        box.setBackgroundColor(Color.parseColor("#061820"));

        final TextView label = new TextView(this);
        label.setTextColor(Color.parseColor("#B8F7FF"));
        label.setTextSize(16);
        box.addView(label);

        View swatch = new View(this);
        LinearLayout.LayoutParams swatchLp =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 26);
        swatchLp.topMargin = 18;
        swatchLp.bottomMargin = 18;
        swatch.setLayoutParams(swatchLp);
        box.addView(swatch);

        final SeekBar bar = new SeekBar(this);
        bar.setMax(359);
        bar.setProgress(Math.round(Core.hue(this)));
        box.addView(bar);

        final Runnable apply = new Runnable() {
            @Override
            public void run() {
                float h = bar.getProgress();
                Core.setHue(SettingsActivity.this, h);
                Core.Palette p = Core.palette(SettingsActivity.this);
                label.setText("Hue " + Math.round(h) + "\u00B0   ACCENT #"
                        + String.format("%06X", p.accent & 0xFFFFFF));
                swatch.setBackground(new SpectraDrawable(h));
            }
        };

        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                apply.run();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        apply.run();
        new AlertDialog.Builder(this)
                .setTitle(R.string.hue_title)
                .setView(box)
                .setPositiveButton(R.string.dlg_apply, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        Core.setHue(SettingsActivity.this, bar.getProgress());
                        IconSwitcher.sync(SettingsActivity.this);
                        rebuild();
                    }
                })
                .setNeutralButton("Reset", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        Core.setHue(SettingsActivity.this, Core.DEFAULT_HUE);
                        IconSwitcher.sync(SettingsActivity.this);
                        rebuild();
                    }
                })
                .setNegativeButton(R.string.dlg_cancel, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        rebuild();
                    }
                })
                .show();
    }

    /** Full hue wheel gradient used as the live preview strip. */
    private static class SpectraDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float hue;

        SpectraDrawable(float hue) {
            this.hue = hue;
            int[] colors = new int[7];
            for (int i = 0; i <= 6; i++) {
                float h = i * 60f;
                colors[i] = Color.HSVToColor(new float[]{h, 0.62f, 1f});
            }
            paint.setShader(new LinearGradient(0, 0, 1080, 0, colors, null,
                    Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            canvas.drawRect(b, paint);
            Paint mark = new Paint(Paint.ANTI_ALIAS_FLAG);
            mark.setStyle(Paint.Style.STROKE);
            mark.setStrokeWidth(4f);
            mark.setColor(Color.WHITE);
            float x = b.left + b.width() * (hue / 360f);
            canvas.drawRect(new RectF(x - 8, b.top, x + 8, b.bottom), mark);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.OPAQUE;
        }
    }

    private void cycleGrid() {
        int[][] options = {{4, 2}, {5, 2}, {6, 2}, {4, 3}, {5, 3}};
        int idx = 0;
        for (int i = 0; i < options.length; i++) {
            if (options[i][0] == layout.cols && options[i][1] == layout.rows) {
                idx = i;
                break;
            }
        }
        idx = (idx + 1) % options.length;
        layout.cols = options[idx][0];
        layout.rows = options[idx][1];
        Core.save(this, layout);
        android.util.Log.i("HudSet", "grid -> " + layout.cols + "x" + layout.rows);
        rebuild();
    }

    @Override
    public void onBackPressed() {
        if (mode != ROOT) {
            mode = ROOT;
            rebuild();
            return;
        }
        startActivity(new Intent(this, HomeActivity.class));
        finish();
    }
}
