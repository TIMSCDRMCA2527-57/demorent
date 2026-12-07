package com.rent2start.activities;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.gson.JsonObject;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Profile;
import com.rent2start.common.models.RoleApplication;
import com.rent2start.network.LenderApplicationApi;
import com.rent2start.network.ProfilesApi;
import com.rent2start.network.SupabaseClient;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LenderApplicationActivity extends AppCompatActivity {
    private static final String TAG = "LenderApplication";

    private EditText nameEdit, emailEdit, mobileEdit, addressEdit, businessNameEdit, businessAddressEdit;
    private RadioGroup lenderTypeGroup;
    private Button submitBtn;
    private ProgressBar progress;
    private TextView formError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lender_application);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        nameEdit = findViewById(R.id.nameEdit);
        emailEdit = findViewById(R.id.emailEdit);
        mobileEdit = findViewById(R.id.mobileEdit);
        addressEdit = findViewById(R.id.addressEdit);
        businessNameEdit = findViewById(R.id.businessNameEdit);
        lenderTypeGroup = findViewById(R.id.lenderTypeGroup);
        businessAddressEdit = findViewById(R.id.businessAddressEdit);
        submitBtn = findViewById(R.id.submitBtn);
        progress = findViewById(R.id.progress);
        formError = findViewById(R.id.formError);

        emailEdit.setText(SessionManager.getInstance().getEmail());
        submitBtn.setOnClickListener(v -> submit());
        prefillFromProfile();
    }

    private void prefillFromProfile() {
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) return;
        ProfilesApi api = SupabaseClient.get().create(ProfilesApi.class);
        api.getMyProfile("eq." + userId, "*").enqueue(new Callback<List<Profile>>() {
            public void onResponse(Call<List<Profile>> c, Response<List<Profile>> r) {
                if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                    Profile p = r.body().get(0);
                    if (p.full_name != null && !p.full_name.isEmpty()) nameEdit.setText(p.full_name);
                    if (p.phone != null && !p.phone.isEmpty()) mobileEdit.setText(p.phone);
                }
            }
            public void onFailure(Call<List<Profile>> c, Throwable t) { }
        });
    }

    private void submit() {
        String name = nameEdit.getText().toString().trim();
        String mobile = mobileEdit.getText().toString().trim();
        String address = addressEdit.getText().toString().trim();
        String businessAddress = businessAddressEdit.getText().toString().trim();

        if (TextUtils.isEmpty(name)) { showError("Name required"); return; }
        if (mobile.length() != 10) { showError("Mobile must be 10 digits"); return; }
        if (TextUtils.isEmpty(businessAddress)) { showError("Business address required"); return; }

        String lenderType = lenderTypeGroup.getCheckedRadioButtonId() == R.id.rbBusiness
                ? "Business Owner" : "Individual";

        JsonObject notes = new JsonObject();
        notes.addProperty("businessName", businessNameEdit.getText().toString().trim());
        notes.addProperty("lenderType", lenderType);
        notes.addProperty("businessAddress", businessAddress);
        notes.addProperty("address", address);
        notes.addProperty("mobile", mobile);

        RoleApplication app = new RoleApplication();
        app.user_id = SessionManager.getInstance().getUserId();
        app.requested_role = "LENDER";
        app.status = "PENDING";
        app.notes = notes;

        formError.setVisibility(View.GONE);
        setSaving(true);

        LenderApplicationApi api = SupabaseClient.get().create(LenderApplicationApi.class);
        api.submit(app).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) {
                    Toast.makeText(LenderApplicationActivity.this, R.string.application_submitted, Toast.LENGTH_LONG).show();
                    finish();
                } else {
                    String body = readBody(r);
                    Log.e(TAG, "Application submit failed: HTTP " + r.code() + " " + body);
                    setSaving(false);
                    showError("Submission failed (" + r.code() + ")");
                }
            }
            public void onFailure(Call<Void> c, Throwable t) {
                Log.e(TAG, "Application submit error", t);
                setSaving(false);
                showError("Network error: " + t.getMessage());
            }
        });
    }

    private String readBody(Response<?> r) {
        try { return r.errorBody() != null ? r.errorBody().string() : ""; }
        catch (Exception e) { return ""; }
    }

    private void setSaving(boolean saving) {
        submitBtn.setEnabled(!saving);
        progress.setVisibility(saving ? View.VISIBLE : View.GONE);
    }

    private void showError(String message) {
        formError.setText(message);
        formError.setVisibility(View.VISIBLE);
    }
}