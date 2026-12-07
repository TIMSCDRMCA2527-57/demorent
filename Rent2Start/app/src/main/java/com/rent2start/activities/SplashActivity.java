package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Role;
import com.rent2start.network.SupabaseClient;
import com.rent2start.network.UserRolesApi;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SplashActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            SessionManager sessionManager = SessionManager.getInstance();
            if (sessionManager.hasValidTokens()) {
                routeByRole(sessionManager.getUserId());
            } else {
                startActivity(new Intent(this, LoginActivity.class));
                finish();
            }
        }, 800);
    }

    private void routeByRole(String userId) {
        SupabaseClient.get().create(UserRolesApi.class)
                .getMyRoles("eq." + userId, "role")
                .enqueue(new Callback<List<Role>>() {
                    @Override
                    public void onResponse(Call<List<Role>> call, Response<List<Role>> response) {
                        Class<?> target;
                        if (response.isSuccessful() && response.body() != null) {
                            target = resolveTargetActivity(response.body());
                        } else {
                            target = RenterMainActivity.class;
                        }
                        startActivity(new Intent(SplashActivity.this, target));
                        finish();
                    }

                    @Override
                    public void onFailure(Call<List<Role>> call, Throwable t) {
                        startActivity(new Intent(SplashActivity.this, RenterMainActivity.class));
                        finish();
                    }
                });
    }

    private Class<?> resolveTargetActivity(List<Role> roles) {
        boolean isAdmin = false;
        boolean isLender = false;
        boolean isDeliveryAgent = false;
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
