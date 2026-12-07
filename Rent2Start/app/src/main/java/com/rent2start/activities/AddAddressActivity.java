package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Address;
import com.rent2start.common.models.Profile;
import com.rent2start.network.AddressesApi;
import com.rent2start.network.ProfilesApi;
import com.rent2start.network.SupabaseClient;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AddAddressActivity extends AppCompatActivity {
    private EditText name, mobile, line1, line2, city, state, pincode;
    private Button save;
    private String editId = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_address);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());
        name = findViewById(R.id.name);
        mobile = findViewById(R.id.mobile);
        line1 = findViewById(R.id.line1);
        line2 = findViewById(R.id.line2);
        city = findViewById(R.id.city);
        state = findViewById(R.id.state);
        pincode = findViewById(R.id.pincode);
        save = findViewById(R.id.save);
        editId = getIntent().getStringExtra("address_id");
        if (editId != null) {
            loadExisting(editId);
            save.setText("Update");
        } else {
            loadProfile();
        }
        save.setOnClickListener(v -> save());
    }

    private void loadExisting(String id) {
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) return;
        AddressesApi api = SupabaseClient.get().create(AddressesApi.class);
        api.list("eq." + userId, "*").enqueue(new Callback<List<Address>>() {
            public void onResponse(Call<List<Address>> c, Response<List<Address>> r) {
                if (r.isSuccessful() && r.body() != null) {
                    for (Address a : r.body()) {
                        if (id.equals(a.id)) {
                            name.setText(a.full_name);
                            mobile.setText(a.phone);
                            line1.setText(a.line1);
                            line2.setText(a.line2);
                            city.setText(a.city);
                            state.setText(a.state);
                            pincode.setText(a.pincode);
                            break;
                        }
                    }
                }
            }
            public void onFailure(Call<List<Address>> c, Throwable t) { Toast.makeText(AddAddressActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show(); }
        });
    }

    private void loadProfile() {
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) return;
        ProfilesApi api = SupabaseClient.get().create(ProfilesApi.class);
        api.getMyProfile("eq." + userId, "*").enqueue(new Callback<List<Profile>>() {
            public void onResponse(Call<List<Profile>> c, Response<List<Profile>> r) {
                if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                    Profile p = r.body().get(0);
                    if (p.full_name != null && !p.full_name.isEmpty()) name.setText(p.full_name);
                    String phone = (p.phone != null && !p.phone.isEmpty()) ? p.phone : p.mobile;
                    if (phone != null && !phone.isEmpty()) mobile.setText(phone);
                }
            }
            public void onFailure(Call<List<Profile>> c, Throwable t) { }
        });
    }

    private void save() {
        String n = name.getText().toString().trim();
        String m = mobile.getText().toString().trim();
        String l1 = line1.getText().toString().trim();
        String c = city.getText().toString().trim();
        String s = state.getText().toString().trim();
        String p = pincode.getText().toString().trim();
        if (TextUtils.isEmpty(n) || TextUtils.isEmpty(l1) || TextUtils.isEmpty(c) || TextUtils.isEmpty(s)) {
            Toast.makeText(this, "Fill required fields", Toast.LENGTH_SHORT).show(); return;
        }
        if (m.length() != 10) { Toast.makeText(this, "Mobile must be 10 digits", Toast.LENGTH_SHORT).show(); return; }
        if (p.length() != 6) { Toast.makeText(this, "PIN must be 6 digits", Toast.LENGTH_SHORT).show(); return; }

        Address a = new Address();
        a.user_id = SessionManager.getInstance().getUserId();
        a.full_name = n;
        a.phone = m;
        a.line1 = l1;
        a.line2 = line2.getText().toString().trim();
        a.city = c;
        a.state = s;
        a.pincode = p;
        a.is_default = false;

        AddressesApi api = SupabaseClient.get().create(AddressesApi.class);
        Call<Void> call = (editId == null) ? api.add(a) : api.update("eq." + editId, a);
        call.enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) { Toast.makeText(AddAddressActivity.this, "Saved", Toast.LENGTH_SHORT).show(); finish(); }
                else Toast.makeText(AddAddressActivity.this, "Failed", Toast.LENGTH_SHORT).show();
            }
            public void onFailure(Call<Void> c, Throwable t) { Toast.makeText(AddAddressActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show(); }
        });
    }
}
