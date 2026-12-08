package com.rphud.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class HomeActivity extends Activity implements HomeView.Host {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private HomeView view;
    private Core.Layout layout;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            // real telemetry first, then repaint the HUD readouts
            Telemetry.read(HomeActivity.this);

            if (view != null) {
                view.refreshClock();
            }
            handler.postDelayed(this, 5000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        layout = Core.load(this);
        Core.syncInstalled(this, layout);
        Telemetry.read(this);
        IconSwitcher.sync(this);
        view = new HomeView(this, this);
        setContentView(view);
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemBars();
        layout = Core.load(this);
        if (view != null) {
            view.reload(layout);
            view.setAnimating(true);
        }
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
        if (view != null) view.setAnimating(false);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    private void hideSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    @Override
    public void onBackPressed() {
        if (view != null && view.handleBack()) return;
    }

    // ---------------- HomeView.Host ----------------

    @Override
    public void openFolder(String folderId) {
        Intent i = new Intent(this, FolderActivity.class);
        i.putExtra(FolderActivity.EXTRA_FOLDER, folderId);
        startActivity(i);
    }

    @Override
    public void openDrawer() {
        startActivity(new Intent(this, AppDrawerActivity.class));
    }

    @Override
    public void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    @Override
    public void showSlotMenu(final int page, final int index, final boolean dock) {
        final Core.Slot slot = slotAt(page, index, dock);
        if (slot == null || slot.isEmpty()) {
            showEmptyMenu(page, index, dock);
            return;
        }
        final List<String> actions = new ArrayList<>();
        actions.add(getString(R.string.action_open));
        if ("app".equals(slot.type)) {
            actions.add(getString(R.string.action_info));
            actions.add(getString(R.string.action_remove));
        } else if ("folder".equals(slot.type)) {
            actions.add(getString(R.string.action_open));
            actions.add(getString(R.string.action_remove));
        } else {
            actions.add(getString(R.string.action_remove));
        }

        new AlertDialog.Builder(this)
                .setTitle(titleOf(slot))
                .setItems(actions.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        String action = actions.get(which);
                        if (action.equals(getString(R.string.action_open))) {
                            activateSlot(slot);
                        } else if (action.equals(getString(R.string.action_info))) {
                            openAppInfo(slot.value);
                        } else if (action.equals(getString(R.string.action_remove))) {
                            setSlot(page, index, dock, Core.Slot.empty());
                        }
                    }
                })
                .show();
    }

    @Override
    public void showEmptyMenu(final int page, final int index, final boolean dock) {
        final String[] actions = {getString(R.string.action_add_app),
                getString(R.string.action_all_apps), getString(R.string.action_settings)};
        new AlertDialog.Builder(this)
                .setItems(actions, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) pickApp(page, index, dock);
                        else if (which == 1) openDrawer();
                        else openSettings();
                    }
                })
                .show();
    }

    private void pickApp(final int page, final int index, final boolean dock) {
        final List<Core.App> apps = Core.apps(this);
        final String[] labels = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) labels[i] = apps.get(i).label;
        new AlertDialog.Builder(this)
                .setTitle(R.string.action_add_app)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        setSlot(page, index, dock, Core.Slot.app(apps.get(which).pkg));
                    }
                })
                .show();
    }

    private void openAppInfo(String pkg) {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.parse("package:" + pkg));
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, pkg, Toast.LENGTH_SHORT).show();
        }
    }

    private Core.Slot slotAt(int page, int index, boolean dock) {
        if (dock) {
            return index >= 0 && index < layout.dock.size() ? layout.dock.get(index) : null;
        }
        if (page < 0 || page >= layout.pages.size()) return null;
        List<Core.Slot> slots = layout.pages.get(page);
        return index >= 0 && index < slots.size() ? slots.get(index) : null;
    }

    private String titleOf(Core.Slot slot) {
        if ("app".equals(slot.type)) {
            Core.App a = Core.find(this, slot.value);
            return a == null ? slot.value : a.label;
        }
        if ("folder".equals(slot.type)) {
            return "emu".equals(slot.value) ? getString(R.string.folder_emulators)
                    : getString(R.string.folder_software);
        }
        return slot.type;
    }

    private void activateSlot(Core.Slot slot) {
        if ("app".equals(slot.type)) Core.launch(this, slot.value);
        else if ("folder".equals(slot.type)) openFolder(slot.value);
        else if ("power".equals(slot.type)) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS));
            } catch (Exception ignored) {
            }
        } else if ("drawer".equals(slot.type)) openDrawer();
    }

    private void setSlot(int page, int index, boolean dock, Core.Slot slot) {
        if (dock) {
            while (layout.dock.size() <= index) layout.dock.add(Core.Slot.empty());
            layout.dock.set(index, slot);
        } else {
            while (layout.pages.size() <= page) layout.pages.add(new ArrayList<Core.Slot>());
            List<Core.Slot> slots = layout.pages.get(page);
            while (slots.size() <= index) slots.add(Core.Slot.empty());
            slots.set(index, slot);
        }
        Core.save(this, layout);
        view.reload(layout);
    }
}
