package com.example.todo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;

public class MainActivity extends Activity {

    private static final class Task {
        final String title;
        boolean done;

        Task(String title, boolean done) {
            this.title = title;
            this.done = done;
        }
    }

    private final ArrayList<Task> tasks = new ArrayList<>();
    private ArrayAdapter<Task> adapter;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("tasks", MODE_PRIVATE);
        load();

        int pad = Math.round(16 * getResources().getDisplayMetrics().density);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout row = new LinearLayout(this);
        EditText input = new EditText(this);
        input.setHint(R.string.hint);
        input.setSingleLine(true);
        row.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        Button add = new Button(this);
        add.setText(R.string.add);
        row.addView(add);
        root.addView(row);

        TextView tip = new TextView(this);
        tip.setText(R.string.tip);
        tip.setPadding(0, pad / 2, 0, pad / 2);
        root.addView(tip);

        ListView list = new ListView(this);
        TextView empty = new TextView(this);
        empty.setText(R.string.empty);
        empty.setTextSize(18);

        adapter = new ArrayAdapter<Task>(this, android.R.layout.simple_list_item_1, tasks) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView view = (TextView) super.getView(position, convertView, parent);
                Task task = tasks.get(position);
                view.setText(task.title);
                view.setPaintFlags(task.done
                        ? view.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG
                        : view.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
                view.setAlpha(task.done ? 0.5f : 1f);
                return view;
            }
        };
        list.setAdapter(adapter);
        root.addView(empty);
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        list.setEmptyView(empty);

        add.setOnClickListener(v -> {
            String title = input.getText().toString().trim();
            if (title.isEmpty()) {
                return;
            }
            tasks.add(new Task(title, false));
            input.setText("");
            changed();
        });

        list.setOnItemClickListener((parent, view, position, id) -> {
            Task task = tasks.get(position);
            task.done = !task.done;
            changed();
        });

        list.setOnItemLongClickListener((parent, view, position, id) -> {
            Task task = tasks.get(position);
            new AlertDialog.Builder(this)
                    .setTitle(R.string.delete_title)
                    .setMessage(task.title)
                    .setPositiveButton(R.string.delete, (dialog, which) -> {
                        tasks.remove(task);
                        changed();
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
            return true;
        });

        setContentView(root);
    }

    private void changed() {
        adapter.notifyDataSetChanged();
        JSONArray array = new JSONArray();
        for (Task task : tasks) {
            try {
                array.put(new JSONObject().put("title", task.title).put("done", task.done));
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
        }
        prefs.edit().putString("items", array.toString()).apply();
    }

    private void load() {
        try {
            JSONArray array = new JSONArray(prefs.getString("items", "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                tasks.add(new Task(item.getString("title"), item.getBoolean("done")));
            }
        } catch (JSONException e) {
            tasks.clear();
        }
    }
}
