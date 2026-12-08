package com.cmart.billing;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.cmart.billing.api.ApiCallHandler;
import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.Map;

public class LoginActivity extends AppCompatActivity {

    private EditText etUsername, etPassword;
    private Button btnLogin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);

        btnLogin.setOnClickListener(v -> doLogin());
    }

    private void doLogin() {
        String user = etUsername.getText().toString().trim();
        String pass = etPassword.getText().toString().trim();
        if (user.isEmpty() || pass.isEmpty()) {
            Toast.makeText(this, "Enter username and password", Toast.LENGTH_SHORT).show();
            return;
        }

        btnLogin.setEnabled(false);
        Map<String, Object> body = new HashMap<>();
        body.put("username", user);
        body.put("password", pass);
        body.put("deviceInfo", android.os.Build.MODEL);

        ApiCallHandler.post(this, "/api/auth/login", body, new ApiCallHandler.JsonCallback() {
            @Override
            public void onSuccess(JsonObject json) {
                btnLogin.setEnabled(true);
                long loginId = json.has("loginId") && !json.get("loginId").isJsonNull()
                        ? json.get("loginId").getAsLong() : -1L;
                long userId = json.has("userId") && !json.get("userId").isJsonNull()
                        ? json.get("userId").getAsLong() : 1L;
                String token = json.has("sessionToken") && !json.get("sessionToken").isJsonNull()
                        ? json.get("sessionToken").getAsString() : "";

                ApiCallHandler.saveSession(LoginActivity.this, loginId, userId, token);
                startActivity(new Intent(LoginActivity.this, MainActivity.class));
                finish();
            }

            @Override
            public void onError(int statusCode, String message) {
                btnLogin.setEnabled(true);
                Toast.makeText(LoginActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}