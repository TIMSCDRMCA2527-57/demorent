package com.rent2start.activities;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.rent2start.R;
import com.rent2start.admin.fragments.AdminApplicationsFragment;
import com.rent2start.admin.fragments.AdminOrdersFragment;
import com.rent2start.admin.fragments.AdminUsersFragment;

public class AdminMainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main_admin);
        BottomNavigationView nav = findViewById(R.id.bottomNav);

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.container, new AdminApplicationsFragment())
                    .commit();
        }

        nav.setOnItemSelectedListener(item -> {
            Fragment selected;
            int id = item.getItemId();
            if (id == R.id.nav_applications) {
                selected = new AdminApplicationsFragment();
            } else if (id == R.id.nav_users) {
                selected = new AdminUsersFragment();
            } else if (id == R.id.nav_orders) {
                selected = new AdminOrdersFragment();
            } else if (id == R.id.nav_more) {
                selected = new AdminApplicationsFragment();
            } else {
                selected = new AdminApplicationsFragment();
            }
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.container, selected)
                    .commit();
            return true;
        });
    }
}
