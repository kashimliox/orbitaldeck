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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Folder contents; long-press edits membership. */
public class FolderActivity extends ListActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    public static final String EXTRA_FOLDER = "folder";

    private String folderId;
    private Core.Layout layout;
    private final List<Core.App> items = new ArrayList<>();
    private ArrayAdapter<Core.App> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        folderId = getIntent().getStringExtra(EXTRA_FOLDER);
        if (folderId == null) folderId = "emu";
        layout = Core.load(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#02070B"));

        TextView title = new TextView(this);
        title.setText("emu".equals(folderId) ? R.string.folder_emulators : R.string.folder_software);
        title.setTextColor(Color.parseColor("#63E7FF"));
        title.setTextSize(20);
        title.setPadding(36, 26, 36, 8);
        root.addView(title);

        ListView list = new ListView(this);
        list.setId(android.R.id.list);
        list.setBackgroundColor(Color.parseColor("#02070B"));
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        adapter = new ArrayAdapter<Core.App>(this, android.R.layout.simple_list_item_1, items) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                LinearLayout row = new LinearLayout(FolderActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(28, 18, 28, 18);
                row.setBackgroundColor(Color.parseColor("#061820"));

                ImageView icon = new ImageView(FolderActivity.this);
                android.graphics.Bitmap bmp = Core.displayIcon(FolderActivity.this,
                        getItem(position).pkg, 96);
                if (bmp != null) icon.setImageBitmap(bmp);
                row.addView(icon, new LinearLayout.LayoutParams(64, 64));

                TextView label = new TextView(FolderActivity.this);
                label.setText(getItem(position).label);
                label.setTextColor(Color.parseColor("#E0FAFF"));
                label.setTextSize(16);
                label.setPadding(26, 0, 0, 0);
                row.addView(label);
                return row;
            }
        };
        setListAdapter(adapter);
        reload();
    }

    private void reload() {
        layout = Core.load(this);
        items.clear();
        items.addAll(Core.folderApps(this, layout, folderId));
        adapter.notifyDataSetChanged();
    }

    @Override
    protected void onListItemClick(ListView l, View v, int position, long id) {
        Core.launch(this, items.get(position).pkg);
        finish();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        reload();
    }

    @Override
    public void onBackPressed() {
        startActivity(new Intent(this, HomeActivity.class));
        finish();
    }
}
