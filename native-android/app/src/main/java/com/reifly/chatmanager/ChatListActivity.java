package com.reifly.chatmanager;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ListView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class ChatListActivity extends Activity {
    private final List<JSONObject> chats = new ArrayList<>();
    private ChatListAdapter adapter;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_chat_list);
        ListView list = findViewById(R.id.chatListView);
        adapter = new ChatListAdapter(this, chats);
        list.setAdapter(adapter);

        list.setOnItemClickListener((p, v, pos, id) -> {
            JSONObject c = chats.get(pos);
            Intent i = new Intent(this, ChatActivity.class);
            i.putExtra("chatId", c.optInt("id"));
            i.putExtra("chatName", c.optString("name"));
            i.putExtra("isGroup", c.optInt("is_group") == 1);
            i.putExtra("peerKey", c.optString("peer_public_key", ""));
            startActivity(i);
        });

        findViewById(R.id.logoutBtn).setOnClickListener(v -> {
            Api.saveToken(this, "");
            startActivity(new Intent(this, MainActivity.class));
            finish();
        });
        findViewById(R.id.navPeople).setOnClickListener(v -> startActivity(new Intent(this, SearchActivity.class)));
        findViewById(R.id.navProfile).setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
        findViewById(R.id.navChats).setOnClickListener(v -> load());
        load();
    }

    @Override protected void onResume() { super.onResume(); load(); }

    private void load() {
        new Thread(() -> {
            try {
                JSONArray arr = Api.get("/chats", this).getJSONArray("array");
                chats.clear();
                for (int i = 0; i < arr.length(); i++) chats.add(arr.getJSONObject(i));
                runOnUiThread(() -> adapter.notifyDataSetChanged());
            } catch (Exception e) {
                final String m = e.getMessage();
                runOnUiThread(() -> toast(m == null ? "Ошибка сети" : m));
            }
        }).start();
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
