package com.reifly.chatmanager;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class ChatListActivity extends Activity {
    private final List<JSONObject> chats = new ArrayList<>();
    private ChatListAdapter adapter;
    private View drawer, overlay;
    private float drawerWidth;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_chat_list);
        ListView list = findViewById(R.id.chatListView);
        adapter = new ChatListAdapter(this, chats);
        list.setAdapter(adapter);

        drawer = findViewById(R.id.drawer);
        overlay = findViewById(R.id.drawerOverlay);
        drawerWidth = 280 * getResources().getDisplayMetrics().density;
        drawer.setTranslationX(-drawerWidth);

        findViewById(R.id.menuBtn).setOnClickListener(v -> toggleDrawer(true));
        overlay.setOnClickListener(v -> toggleDrawer(false));
        findViewById(R.id.drawerNewChat).setOnClickListener(v -> startActivity(new Intent(this, SearchActivity.class)));
        findViewById(R.id.drawerNewGroup).setOnClickListener(v -> startActivity(new Intent(this, CreateGroupActivity.class)));
        findViewById(R.id.drawerSaved).setOnClickListener(v -> openSaved());
        findViewById(R.id.drawerProfile).setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
        findViewById(R.id.drawerLogout).setOnClickListener(v -> {
            Api.saveToken(this, "");
            startActivity(new Intent(this, MainActivity.class));
            finish();
        });

        findViewById(R.id.newGroupBtn).setOnClickListener(v -> startActivity(new Intent(this, CreateGroupActivity.class)));
        findViewById(R.id.navPeople).setOnClickListener(v -> startActivity(new Intent(this, SearchActivity.class)));
        findViewById(R.id.navProfile).setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
        findViewById(R.id.navChats).setOnClickListener(v -> load());

        list.setOnItemClickListener((p, v, pos, id) -> {
            JSONObject c = chats.get(pos);
            Intent i = new Intent(this, ChatActivity.class);
            i.putExtra("chatId", c.optInt("id"));
            i.putExtra("chatName", c.optString("name"));
            i.putExtra("isGroup", c.optInt("is_group") == 1);
            i.putExtra("peerKey", c.optString("peer_public_key", ""));
            startActivity(i);
        });

        load();
        loadProfile();
    }

    @Override protected void onResume() { super.onResume(); load(); }

    private void openSaved() {
        new Thread(() -> {
            try {
                JSONObject saved = Api.get("/saved", this);
                runOnUiThread(() -> {
                    Intent i = new Intent(this, ChatActivity.class);
                    i.putExtra("chatId", saved.optInt("id"));
                    i.putExtra("chatName", "Избранное");
                    i.putExtra("isGroup", false);
                    i.putExtra("isSaved", true);
                    startActivity(i);
                });
            } catch (Exception e) {
                final String m = e.getMessage();
                runOnUiThread(() -> toast(m == null ? "Ошибка" : m));
            }
        }).start();
    }

    private void toggleDrawer(boolean open) {
        drawer.animate().translationX(open ? 0 : -drawerWidth).setDuration(220);
        overlay.setVisibility(open ? View.VISIBLE : View.GONE);
    }

    private void loadProfile() {
        new Thread(() -> {
            try {
                JSONObject me = Api.get("/me", this);
                final String name = me.optString("display_name", me.optString("username", ""));
                final String user = "@" + me.optString("username", "");
                runOnUiThread(() -> {
                    ((TextView) findViewById(R.id.drawerName)).setText(name);
                    ((TextView) findViewById(R.id.drawerUser)).setText(user);
                    ((TextView) findViewById(R.id.headerAvatar)).setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());
                    ((TextView) findViewById(R.id.drawerAvatar)).setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());
                });
            } catch (Exception ignored) {}
        }).start();
    }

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
