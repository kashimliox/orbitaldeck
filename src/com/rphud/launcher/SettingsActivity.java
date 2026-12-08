package com.rphud.launcher;

import android.app.AlertDialog;
import android.app.ListActivity;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Launcher settings: grid, labels, folder membership, reset. */
public class SettingsActivity extends ListActivity {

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
            rows.add("Grid: " + layout.cols + " x " + layout.rows);
            rows.add("Show app labels: " + (layout.labels ? "ON" : "OFF"));
            rows.add("HUD monochrome icons: " + (Core.hudIcons(this) ? "ON" : "OFF"));
            rows.add("Emulator folder: " + count("emu") + " apps");
            rows.add("Software folder: " + count("soft") + " apps");
            rows.add("Edit emulator folder");
            rows.add("Edit software folder");
            rows.add("Refresh app list");
            rows.add("Reset layout to defaults");
        } else {
            rows.add("Tap to add / remove  (" + ("emu".equals(folderId) ? "EMULATORS" : "SOFTWARE") + ")");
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
            case 5:
                mode = FOLDER_PICK;
                folderId = "emu";
                rebuild();
                break;
            case 6:
                mode = FOLDER_PICK;
                folderId = "soft";
                rebuild();
                break;
            case 7:
                Core.invalidate();
                rebuild();
                break;
            case 8:
                new AlertDialog.Builder(this)
                        .setTitle("Reset layout?")
                        .setMessage("Home screen and folders will return to defaults.")
                        .setPositiveButton("Reset", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int which) {
                                Core.Layout def = Core.defaults(SettingsActivity.this);
                                Core.save(SettingsActivity.this, def);
                                layout = Core.load(SettingsActivity.this);
                                rebuild();
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
                break;
            default:
                break;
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
