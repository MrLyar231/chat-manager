package com.reifly.chatmanager;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class CreateGroupActivity extends Activity {
    private final List<JSONObject> people = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_create_group);
        EditText nameEdit = findViewById(R.id.groupName);
        ListView list = findViewById(R.id.groupPeople);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_multiple_choice, new ArrayList<>());
        list.setAdapter(adapter);
        loadContacts();

        findViewById(R.id.createGroupBtn).setOnClickListener(v -> {
            String name = nameEdit.getText().toString().trim();
            if (name.isEmpty()) { toast("Введите название"); return; }
            JSONArray ids = new JSONArray();
            for (int i = 0; i < list.getCount(); i++) {
                if (list.isItemChecked(i)) ids.put(people.get(i).optInt("id"));
            }
            if (ids.length() < 2) { toast("Выберите минимум 2 участников"); return; }
            JSONObject body = new JSONObject();
            try { body.put("name", name); body.put("memberIds", ids); }
            catch (Exception e) { toast("Ошибка"); return; }
            new Thread(() -> {
                try {
                    JSONObject chat = Api.post("/chats", body, this);
                    runOnUiThread(() -> {
                        Intent i = new Intent(this, ChatActivity.class);
                        i.putExtra("chatId", chat.optInt("id"));
                        i.putExtra("chatName", chat.optString("name"));
                        i.putExtra("isGroup", true);
                        startActivity(i);
                    });
                } catch (Exception e) {
                    final String m = e.getMessage();
                    runOnUiThread(() -> toast(m == null ? "Ошибка" : m));
                }
            }).start();
        });
    }

    private void loadContacts() {
        new Thread(() -> {
            try {
                JSONArray arr = Api.get("/contacts", this).getJSONArray("array");
                people.clear();
                List<String> names = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject u = arr.getJSONObject(i);
                    people.add(u);
                    names.add(u.optString("display_name", u.optString("username")) + " @" + u.optString("username"));
                }
                runOnUiThread(() -> { adapter.clear(); adapter.addAll(names); adapter.notifyDataSetChanged(); });
            } catch (Exception e) {
                final String m = e.getMessage();
                runOnUiThread(() -> toast(m == null ? "Ошибка" : m));
            }
        }).start();
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
