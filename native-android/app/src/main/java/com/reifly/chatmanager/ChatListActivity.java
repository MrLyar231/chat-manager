package com.reifly.chatmanager;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class ChatListActivity extends Activity {
    private final List<JSONObject> chats = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(new ViewGroup.LayoutParams(-1, -1));

        ListView list = new ListView(this);
        list.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1));
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
        list.setAdapter(adapter);
        root.addView(list);

        Button logout = new Button(this);
        logout.setText("Выйти");
        root.addView(logout);
        setContentView(root);

        list.setOnItemClickListener((parent, v, pos, id) -> {
            JSONObject c = chats.get(pos);
            Intent i = new Intent(this, ChatActivity.class);
            i.putExtra("chatId", c.optInt("id"));
            i.putExtra("chatName", c.optString("name"));
            i.putExtra("isGroup", c.optInt("is_group") == 1);
            i.putExtra("peerKey", c.optString("peer_public_key", ""));
            startActivity(i);
        });

        logout.setOnClickListener(v -> {
            Api.saveToken(this, "");
            startActivity(new Intent(this, MainActivity.class));
            finish();
        });

        load();
    }

    @Override
    protected void onResume() { super.onResume(); load(); }

    private void load() {
        new Thread(() -> {
            try {
                JSONArray arr = Api.get("/chats", this).getJSONArray("array");
                chats.clear();
                List<String> names = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject c = arr.getJSONObject(i);
                    chats.add(c);
                    names.add(c.optString("name"));
                }
                runOnUiThread(() -> {
                    adapter.clear(); adapter.addAll(names); adapter.notifyDataSetChanged();
                });
            } catch (Exception e) {
                final String m = e.getMessage();
                runOnUiThread(() -> toast(m == null ? "Ошибка сети" : m));
            }
        }).start();
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
