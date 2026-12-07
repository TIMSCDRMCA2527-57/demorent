package com.rent2start.activities;

import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.AuthResponse;
import com.rent2start.network.AuthApi;
import com.rent2start.network.SupabaseClient;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChangePasswordActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_change_password);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());
        EditText current = findViewById(R.id.currentPass);
        EditText newPass = findViewById(R.id.newPass);
        EditText confirm = findViewById(R.id.confirmPass);
        Button btn = findViewById(R.id.changeBtn);
        btn.setOnClickListener(v -> {
            String c = current.getText().toString();
            String n = newPass.getText().toString();
            String conf = confirm.getText().toString();
            if (TextUtils.isEmpty(c) || TextUtils.isEmpty(n)) { Toast.makeText(this, "Fill all fields", Toast.LENGTH_SHORT).show(); return; }
            if (!n.equals(conf)) { Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show(); return; }
            if (n.length() < 6) { Toast.makeText(this, "Password too short", Toast.LENGTH_SHORT).show(); return; }

            String email = SessionManager.getInstance().getEmail();
            Map<String, String> body = new HashMap<>();
            body.put("email", email);
            body.put("password", c);
            SupabaseClient.get().create(AuthApi.class).signIn(body).enqueue(new Callback<AuthResponse>() {
                public void onResponse(Call<AuthResponse> call, Response<AuthResponse> r) {
                    if (r.isSuccessful() && r.body() != null) {
                        SessionManager.getInstance().saveAuthResponse(r.body());
                        Map<String, Object> updateBody = new HashMap<>();
                        updateBody.put("password", n);
                        SupabaseClient.get().create(AuthApi.class).updateUser(updateBody).enqueue(new Callback<AuthResponse>() {
                            public void onResponse(Call<AuthResponse> c, Response<AuthResponse> resp) {
                                if (resp.isSuccessful()) Toast.makeText(ChangePasswordActivity.this, "Password changed", Toast.LENGTH_SHORT).show();
                                else Toast.makeText(ChangePasswordActivity.this, "Failed to change password", Toast.LENGTH_SHORT).show();
                            }
                            public void onFailure(Call<AuthResponse> c, Throwable t) { Toast.makeText(ChangePasswordActivity.this, "Password change failed", Toast.LENGTH_SHORT).show(); }
                        });
                    } else {
                        Toast.makeText(ChangePasswordActivity.this, "Current password incorrect", Toast.LENGTH_SHORT).show();
                    }
                }
                public void onFailure(Call<AuthResponse> call, Throwable t) { Toast.makeText(ChangePasswordActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show(); }
            });
        });
    }
}
