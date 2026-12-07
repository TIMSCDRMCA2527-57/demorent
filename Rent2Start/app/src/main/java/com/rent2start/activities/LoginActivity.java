package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.rent2start.R;
import com.rent2start.auth.AuthRepository;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.AuthResponse;
import com.rent2start.common.models.Role;
import com.rent2start.network.SupabaseClient;
import com.rent2start.network.UserRolesApi;

import java.util.List;

public class LoginActivity extends AppCompatActivity {
    private TextInputEditText emailOrMobile, password;
    private MaterialButton loginButton;
    private TextView registerLink;
    private AuthRepository repo = new AuthRepository();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        TextInputLayout emailLayout = findViewById(R.id.emailInputLayout);
        TextInputLayout passwordLayout = findViewById(R.id.passwordInputLayout);

        emailOrMobile = (TextInputEditText) emailLayout.getEditText();
        password = (TextInputEditText) passwordLayout.getEditText();
        loginButton = findViewById(R.id.loginButton);
        registerLink = findViewById(R.id.registerLink);

        loginButton.setText(getString(R.string.login));
        loginButton.setOnClickListener(v -> doLogin());
        registerLink.setOnClickListener(v -> navigateToRegister());
    }

    private void navigateToRegister() {
        startActivity(new Intent(LoginActivity.this, RegisterActivity.class));
    }

    private void doLogin() {
        String u = emailOrMobile.getText().toString().trim();
        String p = password.getText().toString();
        if (TextUtils.isEmpty(u) || TextUtils.isEmpty(p)) { Toast.makeText(this, "Fill all fields", Toast.LENGTH_SHORT).show(); return; }

        // If input looks like a mobile number (10 digits), resolve to email first
        if (u.length() == 10 && u.matches("\\d+")) {
            repo.getEmailByMobile(u, new AuthRepository.Callback<String>() {
                @Override
                public void onSuccess(String email) {
                    if (email == null || email.isEmpty()) {
                        Toast.makeText(LoginActivity.this, "Mobile number not found. Please register or use email to log in.", Toast.LENGTH_SHORT).show();
                    } else {
                        signInWithEmail(email, p);
                    }
                }
                @Override
                public void onError(String msg) {
                    Toast.makeText(LoginActivity.this, msg, Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            signInWithEmail(u, p);
        }
    }

    private void signInWithEmail(String email, String password) {
        repo.signIn(email, password, new AuthRepository.Callback<AuthResponse>() {
            public void onSuccess(AuthResponse r) {
                SessionManager.getInstance().saveAuthResponse(r);
                routeAfterLogin();
            }
            public void onError(String m) { Toast.makeText(LoginActivity.this, m, Toast.LENGTH_SHORT).show(); }
        });
    }

    private void routeAfterLogin() {
        SupabaseClient.get().create(UserRolesApi.class)
                .getMyRoles(SessionManager.getInstance().getUserId(), "role")
                .enqueue(new retrofit2.Callback<List<Role>>() {
                    @Override
                    public void onResponse(retrofit2.Call<List<Role>> call, retrofit2.Response<List<Role>> response) {
                        Class<?> target = RenterMainActivity.class;
                        if (response.isSuccessful() && response.body() != null) {
                            target = resolveTargetActivity(response.body());
                        }
                        startActivity(new Intent(LoginActivity.this, target));
                        finish();
                    }

                    @Override
                    public void onFailure(retrofit2.Call<List<Role>> call, Throwable t) {
                        startActivity(new Intent(LoginActivity.this, RenterMainActivity.class));
                        finish();
                    }
                });
    }

    private Class<?> resolveTargetActivity(List<Role> roles) {
        boolean isAdmin = false, isLender = false, isDeliveryAgent = false;
        for (Role role : roles) {
            String r = role.role != null ? role.role : null;
            if ("ADMIN".equals(r)) isAdmin = true;
            else if ("LENDER".equals(r)) isLender = true;
            else if ("DELIVERY_AGENT".equals(r)) isDeliveryAgent = true;
        }
        if (isAdmin) return AdminMainActivity.class;
        if (isLender) return LenderMainActivity.class;
        if (isDeliveryAgent) return DeliveryAgentMainActivity.class;
        return RenterMainActivity.class;
    }
}
