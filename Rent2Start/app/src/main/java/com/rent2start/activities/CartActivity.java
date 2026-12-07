package com.rent2start.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.network.SupabaseClient;
import com.rent2start.renter.fragments.CartFragment;

public class CartActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cart);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.container, new CartFragment())
                    .commit();
        }
    }
}