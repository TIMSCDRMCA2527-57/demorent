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
import com.rent2start.network.SupabaseClient;

public class RegisterActivity extends AppCompatActivity {
    private TextInputEditText fullName, email, mobile, password, confirm;
    private MaterialButton registerButton;
    private TextView loginLink;
    private AuthRepository repo = new AuthRepository();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        TextInputLayout fullNameLayout = findViewById(R.id.fullNameInputLayout);
        TextInputLayout emailLayout = findViewById(R.id.emailInputLayout);
        TextInputLayout mobileLayout = findViewById(R.id.mobileInputLayout);

        fullName = (TextInputEditText) fullNameLayout.getEditText();
        email = (TextInputEditText) emailLayout.getEditText();
        mobile = (TextInputEditText) mobileLayout.getEditText();

        password = findViewById(R.id.passwordEditText);
        confirm = findViewById(R.id.confirmPasswordEditText);
        registerButton = findViewById(R.id.registerButton);
        loginLink = findViewById(R.id.loginLink);

        registerButton.setText(getString(R.string.register));
        registerButton.setOnClickListener(v -> doRegister());
        loginLink.setOnClickListener(v -> navigateToLogin());
    }

    private void navigateToLogin() {
        startActivity(new Intent(RegisterActivity.this, LoginActivity.class));
        finish();
    }

    private void doRegister() {
        String n = fullName.getText().toString().trim();
        String e = email.getText().toString().trim();
        String m = mobile.getText().toString().trim();
        String p = password.getText().toString();
        String c = confirm.getText().toString();
        if (TextUtils.isEmpty(n) || TextUtils.isEmpty(e) || TextUtils.isEmpty(p)) { Toast.makeText(this, "Fill required fields", Toast.LENGTH_SHORT).show(); return; }
        if (!Patterns.EMAIL_ADDRESS.matcher(e).matches()) { Toast.makeText(this, "Enter a valid email address", Toast.LENGTH_SHORT).show(); return; }
        if (!m.isEmpty() && (m.length() != 10 || !m.matches("\\d+"))) { Toast.makeText(this, "Mobile must be 10 digits", Toast.LENGTH_SHORT).show(); return; }
        if (!p.equals(c)) { Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show(); return; }
        repo.signUp(e, p, n, m, new AuthRepository.Callback<AuthResponse>() {
            public void onSuccess(AuthResponse r) {
                // Check if session was returned (email confirmation disabled)
                if (r.access_token != null && r.refresh_token != null) {
                    SessionManager.getInstance().saveAuthResponse(r);
                    startActivity(new Intent(RegisterActivity.this, RenterMainActivity.class));
                    finish();
                } else {
                    // Email confirmation required - user needs to check email
                    Toast.makeText(RegisterActivity.this, "Registration successful! Please check your email to confirm your account.", Toast.LENGTH_LONG).show();
                    startActivity(new Intent(RegisterActivity.this, LoginActivity.class));
                    finish();
                }
            }
            public void onError(String msg) { Toast.makeText(RegisterActivity.this, msg, Toast.LENGTH_SHORT).show(); }
        });
    }
}
