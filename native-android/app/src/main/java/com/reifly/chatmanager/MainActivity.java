package com.reifly.chatmanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

public class MainActivity extends Activity {
    private boolean registerMode = false;
    private EditText userEdit, nickEdit, passEdit, keyEdit;
    private Button tabRegister, tabLogin, goBtn;
    private TextView noteText;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!Api.token(this).isEmpty()) { openChats(); return; }
        setContentView(R.layout.activity_main);

        userEdit = findViewById(R.id.userEdit);
        nickEdit = findViewById(R.id.nickEdit);
        passEdit = findViewById(R.id.passEdit);
        keyEdit = findViewById(R.id.keyEdit);
        tabRegister = findViewById(R.id.tabRegister);
        tabLogin = findViewById(R.id.tabLogin);
        goBtn = findViewById(R.id.goBtn);
        noteText = findViewById(R.id.noteText);

        userEdit.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) {}
            public void onTextChanged(CharSequence s, int a, int b2, int c) {}
            public void afterTextChanged(Editable s) { updateKeyVisibility(); }
        });

        tabRegister.setOnClickListener(v -> setMode(true));
        tabLogin.setOnClickListener(v -> setMode(false));

        goBtn.setOnClickListener(v -> submit());
        setMode(false);
    }

    private void setMode(boolean reg) {
        registerMode = reg;
        nickEdit.setVisibility(reg ? android.view.View.VISIBLE : android.view.View.GONE);
        goBtn.setText(reg ? "Создать аккаунт" : "Войти");
        noteText.setText(reg
                ? "При регистрации задайте пароль — он понадобится для входа."
                : "Вход по юзернейму и паролю.");
        updateKeyVisibility();
    }

    private void updateKeyVisibility() {
        boolean show = registerMode && userEdit.getText().toString().trim().equalsIgnoreCase("minsk");
        keyEdit.setVisibility(show ? android.view.View.VISIBLE : android.view.View.GONE);
    }

    private void submit() {
        String u = userEdit.getText().toString().trim();
        String p = passEdit.getText().toString();
        if (u.isEmpty() || p.isEmpty()) { toast("Введите юзернейм и пароль"); return; }
        JSONObject body = new JSONObject();
        try {
            body.put("username", u);
            body.put("password", p);
            body.put("device", "Android · Java");
            if (registerMode) {
                String n = nickEdit.getText().toString().trim();
                if (n.isEmpty()) { toast("Укажите имя"); return; }
                body.put("displayName", n);
                String k = keyEdit.getText().toString().trim();
                if (!k.isEmpty()) body.put("key", k);
            }
        } catch (Exception e) { toast("Ошибка"); return; }

        toast("Подключаемся...");
        new Thread(() -> {
            try {
                JSONObject res = Api.post(registerMode ? "/register" : "/login", body, this);
                JSONObject uo = res.getJSONObject("user");
                Api.saveToken(this, res.getString("token"));
                Api.saveUsername(this, uo.optString("username", u));
                Api.saveUserId(this, uo.optInt("id", 0));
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
                final String m = e.getMessage();
                runOnUiThread(() -> toast(m == null ? "Ошибка сети" : m));
            }
        }).start();
    }

    private void openChats() {
        startActivity(new Intent(this, ChatListActivity.class));
        finish();
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
