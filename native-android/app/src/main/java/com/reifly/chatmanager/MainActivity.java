package com.reifly.chatmanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

public class MainActivity extends Activity {
    private boolean registerMode = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        if (!Api.token(this).isEmpty()) {
            startActivity(new Intent(this, ChatListActivity.class));
            finish();
            return;
        }

        int pad = 40;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, 100, pad, 40);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView title = new TextView(this);
        title.setText("Chat Manager");
        title.setTextSize(26);
        title.setTextColor(0xFFFFFFFF);
        root.addView(title);

        EditText user = field(root, "Юзернейм");
        EditText nick = field(root, "Никнейм (имя)");
        EditText pass = field(root, "Пароль");
        EditText key = field(root, "Ключ регистрации (для @Minsk)");
        nick.setVisibility(android.view.View.GONE);
        key.setVisibility(android.view.View.GONE);

        Button toggle = new Button(this);
        toggle.setText("Нет аккаунта? Регистрация");
        root.addView(toggle);

        Button go = new Button(this);
        go.setText("Войти");
        root.addView(go);

        TextView note = new TextView(this);
        note.setTextColor(0xFF9AA5B1);
        note.setTextSize(12);
        root.addView(note);

        user.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable s) {
                key.setVisibility(registerMode && s.toString().trim().equalsIgnoreCase("minsk")
                        ? android.view.View.VISIBLE : android.view.View.GONE);
            }
        });

        toggle.setOnClickListener(v -> {
            registerMode = !registerMode;
            nick.setVisibility(registerMode ? android.view.View.VISIBLE : android.view.View.GONE);
            key.setVisibility(registerMode && user.getText().toString().trim().equalsIgnoreCase("minsk")
                    ? android.view.View.VISIBLE : android.view.View.GONE);
            go.setText(registerMode ? "Создать аккаунт" : "Войти");
            toggle.setText(registerMode ? "Уже есть аккаунт? Вход" : "Нет аккаунта? Регистрация");
            note.setText(registerMode
                    ? "При регистрации задайте пароль — он понадобится для входа."
                    : "Вход по юзернейму и паролю.");
        });

        go.setOnClickListener(v -> {
            String u = user.getText().toString().trim();
            String p = pass.getText().toString();
            if (u.isEmpty() || p.isEmpty()) { toast("Введите юзернейм и пароль"); return; }
            JSONObject body = new JSONObject();
            try {
                body.put("username", u);
                body.put("password", p);
                body.put("device", "Android · Java");
                if (registerMode) {
                    String n = nick.getText().toString().trim();
                    if (n.isEmpty()) { toast("Укажите никнейм"); return; }
                    body.put("displayName", n);
                    String k = key.getText().toString().trim();
                    if (!k.isEmpty()) body.put("key", k);
                }
            } catch (Exception e) { toast("Ошибка"); return; }

            toast("Подключаемся...");
            new Thread(() -> {
                try {
                    String path = registerMode ? "/register" : "/login";
                    JSONObject res = Api.post(path, body, this);
                    JSONObject uo = res.getJSONObject("user");
                    Api.saveToken(this, res.getString("token"));
                    Api.saveUsername(this, uo.optString("username", u));
                    String recovery = res.optString("recoveryCode", "");
                    runOnUiThread(() -> {
                        if (!recovery.isEmpty()) {
                            new AlertDialog.Builder(this)
                                    .setTitle("Код восстановления")
                                    .setMessage("Сохраните код: " + recovery + "\nНикому его не передавайте.")
                                    .setPositiveButton("Сохранил", (d, w) -> openChats())
                                    .show();
                        } else openChats();
                    });
                } catch (Exception e) {
                    final String msg = e.getMessage();
                    runOnUiThread(() -> toast(msg == null ? "Ошибка сети" : msg));
                }
            }).start();
        });

        setContentView(root);
    }

    private EditText field(LinearLayout root, String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextColor(0xFFFFFFFF);
        e.setHintTextColor(0xFF8B939B);
        root.addView(e);
        return e;
    }

    private void openChats() {
        startActivity(new Intent(this, ChatListActivity.class));
        finish();
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
