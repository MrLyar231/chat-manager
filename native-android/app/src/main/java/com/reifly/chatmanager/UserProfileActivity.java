package com.reifly.chatmanager;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Base64;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

public class UserProfileActivity extends Activity {
    private int userId;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_user_profile);
        userId = getIntent().getIntExtra("userId", 0);
        String name = getIntent().getStringExtra("displayName");
        String username = getIntent().getStringExtra("username");
        ((TextView) findViewById(R.id.userDisplayName)).setText(name == null ? "" : name);
        ((TextView) findViewById(R.id.userName)).setText("@" + (username == null ? "" : username));
        ((TextView) findViewById(R.id.userBio)).setText(getIntent().getStringExtra("bio"));

        ((Button) findViewById(R.id.writeBtn)).setOnClickListener(v -> {
            JSONObject body = new JSONObject();
            try { body.put("name", "@" + username); JSONArray ids = new JSONArray(); ids.put(userId); body.put("memberIds", ids); }
            catch (Exception ignored) {}
            new Thread(() -> {
                try {
                    JSONObject chat = Api.post("/chats", body, this);
                    runOnUiThread(() -> {
                        Intent i = new Intent(this, ChatActivity.class);
                        i.putExtra("chatId", chat.optInt("id"));
                        i.putExtra("chatName", chat.optString("name"));
                        i.putExtra("isGroup", false);
                        i.putExtra("peerKey", getIntent().getStringExtra("publicKey"));
                        startActivity(i);
                    });
                } catch (Exception e) {
                    final String m = e.getMessage();
                    runOnUiThread(() -> toast(m == null ? "Ошибка" : m));
                }
            }).start();
        });
        load();
    }

    private void load() {
        new Thread(() -> {
            try {
                JSONObject u = Api.get("/users/" + userId, this);
                runOnUiThread(() -> {
                    ((TextView) findViewById(R.id.userDisplayName)).setText(u.optString("display_name", u.optString("username")));
                    ((TextView) findViewById(R.id.userName)).setText("@" + u.optString("username"));
                    ((TextView) findViewById(R.id.userBio)).setText(u.optString("bio", ""));
                    String avatar = u.optString("avatar", "");
                    TextView av = findViewById(R.id.userAvatarBig);
                    if (avatar.startsWith("data:image")) {
                        try {
                            byte[] bytes = Base64.decode(avatar.substring(avatar.indexOf(',') + 1), Base64.DEFAULT);
                            Bitmap bm = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                            av.setText("");
                            av.setBackground(new android.graphics.drawable.BitmapDrawable(getResources(),
                                    Bitmap.createScaledBitmap(bm, 88, 88, true)));
                        } catch (Exception ignored) {}
                    } else {
                        String color = u.optString("avatar_color", "#4fa8f5");
                        try { av.setBackgroundColor(android.graphics.Color.parseColor(color)); } catch (Exception ignored) {}
                        String n = u.optString("display_name", u.optString("username"));
                        av.setText(n.isEmpty() ? "?" : n.substring(0, 1).toUpperCase());
                    }
                });
            } catch (Exception ignored) {}
        }).start();
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
