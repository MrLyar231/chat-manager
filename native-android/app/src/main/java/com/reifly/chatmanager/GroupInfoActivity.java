package com.reifly.chatmanager;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class GroupInfoActivity extends Activity {
    private final List<JSONObject> members = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private int chatId;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_group_info);
        chatId = getIntent().getIntExtra("chatId", 0);
        String name = getIntent().getStringExtra("chatName");
        ((TextView) findViewById(R.id.groupName)).setText(name);
        ((TextView) findViewById(R.id.groupAvatar)).setText(name == null || name.isEmpty()
                ? "👥" : name.substring(0, 1).toUpperCase());
        findViewById(R.id.backBtn).setOnClickListener(v -> finish());

        ListView list = findViewById(R.id.memberList);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            JSONObject u = members.get(pos);
            Intent i = new Intent(this, UserProfileActivity.class);
            i.putExtra("userId", u.optInt("id"));
            i.putExtra("username", u.optString("username"));
            i.putExtra("fromChat", chatId);
            i.putExtra("displayName", u.optString("display_name", u.optString("username")));
            i.putExtra("bio", u.optString("bio", ""));
            i.putExtra("avatarColor", u.optString("avatar_color", "#4fa8f5"));
            i.putExtra("avatar", u.optString("avatar", ""));
            startActivity(i);
        });
        load();
    }

    private void load() {
        new Thread(() -> {
            try {
                JSONObject info = Api.get("/chats/" + chatId + "/members", this);
                JSONArray arr = info.getJSONArray("members");
                members.clear();
                List<String> names = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject u = arr.getJSONObject(i);
                    members.add(u);
                    String display = u.optString("display_name", u.optString("username"));
                    names.add(display + "  @" + u.optString("username"));
                }
                runOnUiThread(() -> {
                    adapter.clear(); adapter.addAll(names); adapter.notifyDataSetChanged();
                    ((TextView) findViewById(R.id.groupCount)).setText(members.size() + " участников");
                });
            } catch (Exception e) {
                final String m = e.getMessage();
                runOnUiThread(() -> Toast.makeText(this, m, Toast.LENGTH_LONG).show());
            }
        }).start();
    }
}
