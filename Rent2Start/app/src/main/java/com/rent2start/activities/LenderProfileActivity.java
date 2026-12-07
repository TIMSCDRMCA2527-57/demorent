package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.gson.JsonObject;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Profile;
import com.rent2start.network.LenderApplicationApi;
import com.rent2start.network.ProfilesApi;
import com.rent2start.network.SupabaseClient;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LenderProfileActivity extends AppCompatActivity {
    private TextView nameText, emailText, phoneText, businessNameText, lenderTypeText,
            businessAddressText, descriptionText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lender_profile);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        nameText = findViewById(R.id.nameText);
        emailText = findViewById(R.id.emailText);
        phoneText = findViewById(R.id.phoneText);
        businessNameText = findViewById(R.id.businessNameText);
        lenderTypeText = findViewById(R.id.lenderTypeText);
        businessAddressText = findViewById(R.id.businessAddressText);
        descriptionText = findViewById(R.id.descriptionText);
        Button editBtn = findViewById(R.id.editBtn);

        emailText.setText(SessionManager.getInstance().getEmail());
        editBtn.setOnClickListener(v -> startActivity(new Intent(this, EditProfileActivity.class)));

        loadProfile();
        loadBusiness();
    }

    private void loadProfile() {
        String userId = SessionManager.getInstance().getUserId();
        ProfilesApi api = SupabaseClient.get().create(ProfilesApi.class);
        api.getMyProfile("eq." + userId, "*").enqueue(new Callback<List<Profile>>() {
            public void onResponse(Call<List<Profile>> c, Response<List<Profile>> r) {
                if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                    Profile p = r.body().get(0);
                    nameText.setText(p.full_name != null ? p.full_name : getString(R.string.renter_name));
                    phoneText.setText(p.phone != null ? p.phone : getString(R.string.not_available));
                }
            }
            public void onFailure(Call<List<Profile>> c, Throwable t) { }
        });
    }

    private void loadBusiness() {
        LenderApplicationApi api = SupabaseClient.get().create(LenderApplicationApi.class);
        api.getStatus().enqueue(new Callback<JsonObject>() {
            public void onResponse(Call<JsonObject> c, Response<JsonObject> r) {
                if (r.isSuccessful() && r.body() != null) {
                    JsonObject o = r.body();
                    businessNameText.setText(str(o, "businessName"));
                    lenderTypeText.setText(str(o, "lenderType"));
                    businessAddressText.setText(str(o, "businessAddress"));
                    descriptionText.setText(str(o, "description"));
                }
            }
            public void onFailure(Call<JsonObject> c, Throwable t) { }
        });
    }

    private String str(JsonObject o, String key) {
        if (o.has(key) && !o.get(key).isJsonNull()) {
            String v = o.get(key).getAsString();
            return v.isEmpty() ? getString(R.string.not_available) : v;
        }
        return getString(R.string.not_available);
    }
}