package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Address;
import com.rent2start.network.AddressesApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.renter.adapters.AddressAdapter;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AddressActivity extends AppCompatActivity {
    private RecyclerView recycler;
    private AddressAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_address);
        recycler = findViewById(R.id.recycler);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AddressAdapter(new ArrayList<>(), new AddressAdapter.Listener() {
            public void onEdit(Address a) {
                Intent i = new Intent(AddressActivity.this, AddAddressActivity.class);
                i.putExtra("address_id", a.id);
                startActivity(i);
            }
            public void onSetDefault(Address a) {}
            public void onDelete(Address a) {}
            public void onSelect(Address a) {}
        }, false);
        recycler.setAdapter(adapter);
        load();
    }

    private void load() {
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) return;
        AddressesApi api = SupabaseClient.get().create(AddressesApi.class);
        api.list("eq." + userId, "*").enqueue(new Callback<List<Address>>() {
            public void onResponse(Call<List<Address>> c, Response<List<Address>> r) {
                if (r.isSuccessful() && r.body() != null) {
                    adapter.setItems(r.body());
                }
            }
            public void onFailure(Call<List<Address>> c, Throwable t) { Toast.makeText(AddressActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show(); }
        });
    }
}
