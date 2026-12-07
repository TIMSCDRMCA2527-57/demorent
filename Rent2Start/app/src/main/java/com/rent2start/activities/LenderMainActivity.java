package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import androidx.appcompat.widget.Toolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.rent2start.R;
import com.rent2start.auth.RoleManager;
import com.rent2start.auth.SessionManager;
import com.rent2start.activities.RenterMainActivity;
import com.rent2start.lender.fragments.LenderDashboardFragment;

public class LenderMainActivity extends AppCompatActivity {
    private BottomNavigationView bottomNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main_lender);
        SessionManager.init(getApplicationContext());
        bottomNav = findViewById(R.id.bottomNav);

        // Wire up top back arrow -> return to renter home
        Toolbar toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) {
            toolbar.setNavigationOnClickListener(v -> {
                Intent i = new Intent(LenderMainActivity.this, RenterMainActivity.class);
                i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                finish();
            });
        }

        // Default: Dashboard fragment
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.container, new LenderDashboardFragment())
                    .commit();
        }

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_dashboard) {
                getSupportFragmentManager().beginTransaction()
                        .replace(R.id.container, new LenderDashboardFragment())
                        .commit();
            } else if (id == R.id.nav_products) {
                startActivity(new android.content.Intent(this, LenderProductsActivity.class));
            } else if (id == R.id.nav_requests) {
                startActivity(new android.content.Intent(this, RentalRequestsActivity.class));
            } else if (id == R.id.nav_earnings) {
                startActivity(new android.content.Intent(this, LenderEarningsActivity.class));
            } else if (id == R.id.nav_profile) {
                startActivity(new android.content.Intent(this, LenderProfileActivity.class));
            }
            return true;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Re-validate lender role on resume to prevent unauthorized access
        RoleManager.loadRoles(SessionManager.getInstance().getUserId(), new RoleManager.Callback() {
            @Override
            public void onRoles(java.util.List<String> roles) {
                if (!RoleManager.isLender(roles) && !RoleManager.isAdmin(roles)) {
                    // User is not a lender - redirect to renter home
                    android.content.Intent i = new android.content.Intent(LenderMainActivity.this, RenterMainActivity.class);
                    i.setFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(i);
                    finish();
                }
            }

            @Override
            public void onError(String msg) {}
        });
    }
}