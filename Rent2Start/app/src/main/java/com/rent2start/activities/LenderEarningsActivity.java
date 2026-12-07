package com.rent2start.activities;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.LenderDashboardStats;
import com.rent2start.network.LenderApi;
import com.rent2start.network.SupabaseClient;

import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LenderEarningsActivity extends AppCompatActivity {
    private TextView totalText, monthText, pendingText, completedText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lender_earnings);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        totalText = findViewById(R.id.totalEarningsText);
        monthText = findViewById(R.id.monthEarningsText);
        pendingText = findViewById(R.id.pendingPaymentsText);
        completedText = findViewById(R.id.completedText);

        load();
    }

    private void load() {
        String userId = SessionManager.getInstance().getUserId();
        LenderApi api = SupabaseClient.get().create(LenderApi.class);
        api.getDashboardStats(userId).enqueue(new Callback<LenderDashboardStats>() {
            public void onResponse(Call<LenderDashboardStats> c, Response<LenderDashboardStats> r) {
                if (r.isSuccessful() && r.body() != null) {
                    LenderDashboardStats s = r.body();
                    totalText.setText(String.format(Locale.US, "₹%.0f", s.totalEarnings));
                    monthText.setText(String.format(Locale.US, "₹%.0f", s.currentMonthEarnings));
                    pendingText.setText(String.format(Locale.US, "₹%.0f", s.pendingPayments));
                    completedText.setText(String.format(Locale.US, "₹%.0f", s.completedRentalPayments));
                }
            }
            public void onFailure(Call<LenderDashboardStats> c, Throwable t) { }
        });
    }
}