package com.reifly.chatmanager;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class ProfileActivity extends Activity {
    private static final int PICK_IMAGE = 11;
    private String avatarData = null;
    private TextView avatarView;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_profile);
        avatarView = findViewById(R.id.profileAvatar);
        EditText name = findViewById(R.id.profileName);
        EditText user = findViewById(R.id.profileUsername);
        EditText bio = findViewById(R.id.profileBio);

        load(name, user, bio);
        findViewById(R.id.backBtn).setOnClickListener(v -> finish());
        findViewById(R.id.pickAvatarBtn).setOnClickListener(v -> pickImage());

        findViewById(R.id.saveProfileBtn).setOnClickListener(v -> {
            String n = name.getText().toString().trim();
            String u = user.getText().toString().trim().replaceAll("^@", "");
            if (n.isEmpty() || u.isEmpty()) { toast("Заполните имя и юзернейм"); return; }
            new Thread(() -> {
                try {
                    JSONObject body = new JSONObject();
                    body.put("displayName", n);
                    body.put("bio", bio.getText().toString().trim());
                    if (avatarData != null) body.put("avatar", avatarData);
                    JSONObject me = Api.post("/me", body, this);
                    Api.saveUsername(this, u);
                    if (!u.equalsIgnoreCase(me.optString("username"))) {
                        JSONObject rename = new JSONObject();
                        rename.put("username", u);
                        me = Api.post("/username", rename, this);
                        Api.saveUsername(this, me.optString("username"));
                    }
                    runOnUiThread(() -> { toast("Сохранено"); finish(); });
                } catch (Exception e) {
                    final String m = e.getMessage();
                    runOnUiThread(() -> toast(m == null ? "Ошибка" : m));
                }
            }).start();
        });
    }

    private void load(EditText name, EditText user, EditText bio) {
        new Thread(() -> {
            try {
                JSONObject me = Api.get("/me", this);
                String avatar = me.optString("avatar", "");
                runOnUiThread(() -> {
                    name.setText(me.optString("display_name", ""));
                    user.setText(me.optString("username", ""));
                    bio.setText(me.optString("bio", ""));
                    if (avatar.startsWith("data:image")) {
                        try {
                            byte[] bytes = Base64.decode(avatar.substring(avatar.indexOf(',') + 1), Base64.DEFAULT);
                            Bitmap bm = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                            avatarView.setText("");
                            avatarView.setBackground(new android.graphics.drawable.BitmapDrawable(getResources(),
                                    Images.circular(bm)));
                        } catch (Exception ignored) {}
                    }
                });
            } catch (Exception e) {
                final String m = e.getMessage();
                runOnUiThread(() -> toast(m == null ? "Ошибка" : m));
            }
        }).start();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK_IMAGE || res != RESULT_OK || data == null || data.getData() == null) return;
        try {
            InputStream in = getContentResolver().openInputStream(data.getData());
            Bitmap bm = BitmapFactory.decodeStream(in);
            in.close();
            float scale = Math.min(1f, 256f / Math.max(bm.getWidth(), bm.getHeight()));
            bm = Bitmap.createScaledBitmap(bm, (int)(bm.getWidth()*scale), (int)(bm.getHeight()*scale), true);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            bm.compress(Bitmap.CompressFormat.JPEG, 82, out);
            avatarData = "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.DEFAULT);
            avatarView.setText("");
            avatarView.setBackground(new android.graphics.drawable.BitmapDrawable(getResources(), Images.circular(bm)));
        } catch (Exception e) { toast("Не удалось прочитать фото: " + e.getMessage()); }
    }

    private void pickImage() {
        Intent get = new Intent(Intent.ACTION_GET_CONTENT);
        get.setType("image/*");
        get.addCategory(Intent.CATEGORY_OPENABLE);
        if (get.resolveActivity(getPackageManager()) != null) {
            startActivityForResult(get, PICK_IMAGE);
            return;
        }
        Intent pick = new Intent(Intent.ACTION_PICK,
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        pick.setType("image/*");
        if (pick.resolveActivity(getPackageManager()) != null) {
            startActivityForResult(pick, PICK_IMAGE);
        } else {
            toast("На устройстве нет приложения-галереи");
        }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
