package com.reifly.chatmanager;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import okhttp3.Request;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

public class ChatActivity extends Activity {
    private int chatId;
    private final List<String> items = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private WebSocket ws;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        chatId = getIntent().getIntExtra("chatId", 0);
        String name = getIntent().getStringExtra("chatName");
        setTitle(name == null ? "Чат" : name);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(new ViewGroup.LayoutParams(-1, -1));

        ListView list = new ListView(this);
        list.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1));
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, items);
        list.setAdapter(adapter);
        root.addView(list);

        LinearLayout row = new LinearLayout(this);
        EditText input = new EditText(this);
        input.setHint("Сообщение...");
        input.setLayoutParams(new LinearLayout.LayoutParams(0, -1, 1));
        Button send = new Button(this);
        send.setText("➤");
        row.addView(input);
        row.addView(send);
        root.addView(row);
        setContentView(root);

        send.setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            if (text.isEmpty()) return;
            input.setText("");
            new Thread(() -> {
                try {
                    JSONObject body = new JSONObject();
                    body.put("text", text);
                    JSONObject msg = Api.post("/chats/" + chatId + "/messages", body, this);
                    runOnUiThread(() -> add(msg));
                } catch (Exception e) {
                    final String m = e.getMessage();
                    runOnUiThread(() -> toast(m == null ? "Ошибка" : m));
                }
            }).start();
        });

        load();
        connectWs();
    }

    @Override
    protected void onDestroy() {
        if (ws != null) ws.close(1000, "exit");
        super.onDestroy();
    }

    private void load() {
        new Thread(() -> {
            try {
                JSONArray arr = Api.get("/chats/" + chatId + "/messages", this).getJSONArray("array");
                runOnUiThread(() -> {
                    items.clear();
                    for (int i = 0; i < arr.length(); i++) add(arr.optJSONObject(i));
                    adapter.notifyDataSetChanged();
                });
            } catch (Exception e) {
                final String m = e.getMessage();
                runOnUiThread(() -> toast(m == null ? "Ошибка" : m));
            }
        }).start();
    }

    private void add(JSONObject m) {
        if (m == null) return;
        String text = m.optString("text", "");
        if (text.startsWith("enc:v1:")) text = "🔒 Зашифрованное сообщение";
        String who = m.optString("username", "");
        items.add(who + ": " + text);
        adapter.notifyDataSetChanged();
    }

    private void connectWs() {
        String url = "wss://chat-manager.reifly231.workers.dev/ws?token=" + Api.token(this);
        Request r = new Request.Builder().url(url).build();
        ws = Api.CLIENT.newWebSocket(r, new WebSocketListener() {
            @Override
            public void onMessage(WebSocket sock, String text) {
                try {
                    JSONObject d = new JSONObject(text);
                    if ("message:new".equals(d.optString("type"))) {
                        JSONObject m = d.getJSONObject("message");
                        if (m.optInt("chat_id") == chatId) runOnUiThread(() -> add(m));
                    }
                } catch (Exception ignored) {}
            }
        });
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
