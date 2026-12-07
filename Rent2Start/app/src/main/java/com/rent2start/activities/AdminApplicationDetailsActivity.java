package com.rent2start.activities;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.network.AdminApi;
import com.rent2start.network.SupabaseClient;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AdminApplicationDetailsActivity extends AppCompatActivity {
    private String id, status;
    private JsonObject notes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_application_details);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        id = getIntent().getStringExtra("id");
        status = getIntent().getStringExtra("status");
        String notesStr = getIntent().getStringExtra("notes");
        try {
            notes = notesStr != null && !notesStr.isEmpty()
                    ? new JsonParser().parse(notesStr).getAsJsonObject() : null;
        } catch (Exception e) { notes = null; }

        ((TextView) findViewById(R.id.nameText)).setText(nz(getIntent().getStringExtra("name"), "Applicant"));
        TextView badge = findViewById(R.id.statusBadge);
        badge.setText(nz(status, "PENDING"));
        badge.setBackgroundResource(badgeBg(nz(status, "PENDING")));

        setRow(R.id.phoneText, "Phone", nz(getIntent().getStringExtra("phone"), getString(R.string.not_available)));
        setRow(R.id.roleText, "Role", "LENDER");
        setRow(R.id.createdText, "Applied On", nz(getIntent().getStringExtra("created_at"), getString(R.string.not_available)));
        setRow(R.id.businessNameText, "Business Name", note("businessName"));
        setRow(R.id.lenderTypeText, "Lender Type", note("lenderType"));
        setRow(R.id.businessAddressText, "Business Address", note("businessAddress"));
        setRow(R.id.addressText, "Address", note("address"));
        setRow(R.id.descriptionText, "Description", note("description"));

        boolean pending = "PENDING".equalsIgnoreCase(status);
        findViewById(R.id.actionRow).setVisibility(pending ? android.view.View.VISIBLE : android.view.View.GONE);
        findViewById(R.id.approveBtn).setOnClickListener(v -> review("APPROVE"));
        findViewById(R.id.rejectBtn).setOnClickListener(v -> confirmReject());
    }

    private void setRow(int resId, String label, String value) {
        ((TextView) findViewById(resId)).setText(label + ": " + value);
    }

    private String note(String key) {
        if (notes != null && notes.has(key) && !notes.get(key).isJsonNull()) {
            String v = notes.get(key).getAsString();
            return v.isEmpty() ? getString(R.string.not_available) : v;
        }
        return getString(R.string.not_available);
    }

    private String nz(String v, String def) {
        return (v == null || v.isEmpty()) ? def : v;
    }

    private int badgeBg(String s) {
        switch (s.toUpperCase()) {
            case "APPROVED": return R.drawable.bg_chip_green;
            case "REJECTED": return R.drawable.bg_chip_red;
            default: return R.drawable.bg_chip_gray;
        }
    }

    private void confirmReject() {
        new AlertDialog.Builder(this)
                .setTitle("Reject application?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reject", (d, w) -> review("REJECT"))
                .show();
    }

    private void review(String decision) {
        String adminId = SessionManager.getInstance().getUserId();
        JsonObject body = new JsonObject();
        body.addProperty("p_application_id", id);
        body.addProperty("p_admin_id", adminId);
        body.addProperty("p_decision", decision);
        AdminApi api = SupabaseClient.get().create(AdminApi.class);
        api.reviewApplication(body).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) {
                    Toast.makeText(AdminApplicationDetailsActivity.this,
                            decision.equals("APPROVE") ? "Application approved" : "Application rejected",
                            Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    Toast.makeText(AdminApplicationDetailsActivity.this, "Action failed (" + r.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }
            public void onFailure(Call<Void> c, Throwable t) {
                Toast.makeText(AdminApplicationDetailsActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}