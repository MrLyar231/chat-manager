package com.reifly.chatmanager;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class SearchActivity extends Activity {
    private final List<JSONObject> people = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_search);
        EditText input = findViewById(R.id.searchEdit);
        ListView list = findViewById(R.id.searchList);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
        list.setAdapter(adapter);

        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) {}
            public void onTextChanged(CharSequence s, int a, int b2, int c) {}
            public void afterTextChanged(Editable s) { search(s.toString().trim()); }
        });

        list.setOnItemClickListener((p, v, pos, id) -> {
            JSONObject u = people.get(pos);
            String name = "@" + u.optString("username");
            new Thread(() -> {
                try {
                    JSONObject body = new JSONObject();
                    body.put("name", name);
                    JSONArray ids = new JSONArray();
                    ids.put(u.optInt("id"));
                    body.put("memberIds", ids);
                    JSONObject chat = Api.post("/chats", body, this);
                    runOnUiThread(() -> {
                        Intent i = new Intent(this, ChatActivity.class);
                        i.putExtra("chatId", chat.optInt("id"));
                        i.putExtra("chatName", chat.optString("name"));
                        i.putExtra("isGroup", false);
                        i.putExtra("peerKey", u.optString("public_key", ""));
                        startActivity(i);
                    });
                } catch (Exception e) {
                    final String m = e.getMessage();
                    runOnUiThread(() -> toast(m == null ? "Ошибка" : m));
                }
            }).start();
        });
    }

    private void search(String q) {
        if (q.length() < 2) return;
        new Thread(() -> {
            try {
                JSONArray arr = Api.get("/users?q=" + java.net.URLEncoder.encode(q, "UTF-8"), this).getJSONArray("array");
                people.clear();
                List<String> names = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject u = arr.getJSONObject(i);
                    people.add(u);
                    names.add((u.optString("display_name", u.optString("username"))) + " @" + u.optString("username"));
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
