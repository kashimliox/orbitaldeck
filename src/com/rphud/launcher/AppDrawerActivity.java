package com.rphud.launcher;

import android.app.ListActivity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** App drawer: search + alphabetical list with real icons. */
public class AppDrawerActivity extends ListActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    private final List<Core.App> shown = new ArrayList<>();
    private ArrayAdapter<Core.App> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Core.invalidate();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#02070B"));

        TextView title = new TextView(this);
        title.setText(R.string.drawer_title);
        title.setTextColor(Color.parseColor("#63E7FF"));
        title.setTextSize(20);
        title.setPadding(36, 26, 36, 8);
        root.addView(title);

        EditText search = new EditText(this);
        search.setHint(R.string.drawer_search);
        search.setTextColor(Color.parseColor("#E0FAFF"));
        search.setHintTextColor(Color.parseColor("#5A7C88"));
        search.setBackgroundColor(Color.parseColor("#061820"));
        root.addView(search);

        ListView list = new ListView(this);
        list.setId(android.R.id.list);
        list.setBackgroundColor(Color.parseColor("#02070B"));
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        adapter = new ArrayAdapter<Core.App>(this, android.R.layout.simple_list_item_1, shown) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                LinearLayout row = new LinearLayout(AppDrawerActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(28, 18, 28, 18);
                row.setBackgroundColor(Color.parseColor("#061820"));

                ImageView icon = new ImageView(AppDrawerActivity.this);
                android.graphics.Bitmap bmp = Core.displayIcon(AppDrawerActivity.this,
                        getItem(position).pkg, 96);
                if (bmp != null) icon.setImageBitmap(bmp);
                row.addView(icon, new LinearLayout.LayoutParams(72, 72));

                TextView label = new TextView(AppDrawerActivity.this);
                label.setText(getItem(position).label);
                label.setTextColor(Color.parseColor("#E0FAFF"));
                label.setTextSize(16);
                label.setPadding(28, 0, 0, 0);
                row.addView(label, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                return row;
            }
        };
        setListAdapter(adapter);

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s0, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s0, int a, int b, int c) {
                filter(s0.toString());
            }

            @Override
            public void afterTextChanged(Editable e) {
            }
        });

        filter("");
    }

    private void filter(String q) {
        shown.clear();
        String query = q.trim().toLowerCase();
        for (Core.App a : Core.apps(this)) {
            if (query.isEmpty() || a.label.toLowerCase().contains(query)
                    || a.pkg.toLowerCase().contains(query)) {
                shown.add(a);
            }
        }
        adapter.notifyDataSetChanged();
    }

    @Override
    protected void onListItemClick(ListView l, View v, int position, long id) {
        Core.launch(this, shown.get(position).pkg);
        finish();
    }

    @Override
    public void onBackPressed() {
        startActivity(new Intent(this, HomeActivity.class));
        finish();
    }
}
