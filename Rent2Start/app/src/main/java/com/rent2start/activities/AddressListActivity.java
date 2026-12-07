package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Address;
import com.rent2start.network.AddressesApi;
import com.rent2start.network.RpcApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.renter.adapters.AddressAdapter;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AddressListActivity extends AppCompatActivity {
    private RecyclerView recycler;
    private ProgressBar progress;
    private TextView emptyCountView, errorMsg;
    private Button retry, addBtn, emptyAddBtn;
    private View emptyState, errorState;
    private AddressAdapter adapter;
    private boolean selectMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_address_list);
        selectMode = getIntent().getBooleanExtra("select_mode", false);

        TextView headerTitle = findViewById(R.id.header_title);
        TextView headerCount = findViewById(R.id.header_count);
        TextView headerSubtitle = findViewById(R.id.header_subtitle);
        if (headerTitle != null) headerTitle.setText(R.string.saved_addresses_title);
        if (headerSubtitle != null) headerSubtitle.setText(R.string.saved_addresses_subtitle);

        recycler = findViewById(R.id.recycler);
        progress = findViewById(R.id.progress);
        emptyState = findViewById(R.id.empty_state);
        emptyAddBtn = findViewById(R.id.empty_add_btn);
        errorState = findViewById(R.id.error_state);
        errorMsg = findViewById(R.id.error_message);
        retry = findViewById(R.id.error_retry);
        addBtn = findViewById(R.id.addBtn);

        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AddressAdapter(new ArrayList<>(), new AddressAdapter.Listener() {
            public void onEdit(Address a) {
                Intent i = new Intent(AddressListActivity.this, AddAddressActivity.class);
                i.putExtra("address_id", a.id);
                startActivity(i);
            }
            public void onSetDefault(Address a) { setDefault(a); }
            public void onDelete(Address a) { confirmDelete(a); }
            public void onSelect(Address a) {
                Intent res = new Intent();
                res.putExtra("address_id", a.id);
                res.putExtra("address_label", a.full_name + " - " + a.line1);
                setResult(RESULT_OK, res);
                finish();
            }
        }, selectMode);
        recycler.setAdapter(adapter);

        if (emptyAddBtn != null) {
            emptyAddBtn.setOnClickListener(v -> startActivity(new Intent(this, AddAddressActivity.class)));
        }
        addBtn.setOnClickListener(v -> startActivity(new Intent(this, AddAddressActivity.class)));
        if (retry != null) {
            retry.setOnClickListener(v -> load());
        }

        load();
    }

    private void showLoading() {
        progress.setVisibility(View.VISIBLE);
        recycler.setVisibility(View.GONE);
        if (emptyState != null) emptyState.setVisibility(View.GONE);
        if (errorState != null) errorState.setVisibility(View.GONE);
        addBtn.setEnabled(false);
    }

    private void showContent(int count) {
        progress.setVisibility(View.GONE);
        recycler.setVisibility(View.VISIBLE);
        if (emptyState != null) emptyState.setVisibility(View.GONE);
        if (errorState != null) errorState.setVisibility(View.GONE);
        addBtn.setEnabled(true);

        TextView headerCount = findViewById(R.id.header_count);
        if (headerCount != null) {
            headerCount.setText(getString(R.string.addresses_count, count));
            headerCount.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        }
    }

    private void showEmpty() {
        progress.setVisibility(View.GONE);
        recycler.setVisibility(View.GONE);
        if (emptyState != null) emptyState.setVisibility(View.VISIBLE);
        if (errorState != null) errorState.setVisibility(View.GONE);
        addBtn.setEnabled(true);

        TextView headerCount = findViewById(R.id.header_count);
        if (headerCount != null) headerCount.setVisibility(View.GONE);
    }

    private void showError(String message) {
        progress.setVisibility(View.GONE);
        recycler.setVisibility(View.GONE);
        if (emptyState != null) emptyState.setVisibility(View.GONE);
        if (errorState != null) errorState.setVisibility(View.VISIBLE);
        if (errorMsg != null && message != null) errorMsg.setText(message);
        addBtn.setEnabled(true);

        TextView headerCount = findViewById(R.id.header_count);
        if (headerCount != null) headerCount.setVisibility(View.GONE);
    }

    private void load() {
        showLoading();
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) {
            showError(getString(R.string.address_load_error));
            return;
        }
        AddressesApi api = SupabaseClient.get().create(AddressesApi.class);
        api.list("eq." + userId, "*").enqueue(new Callback<List<Address>>() {
            public void onResponse(Call<List<Address>> c, Response<List<Address>> r) {
                if (r.isSuccessful() && r.body() != null) {
                    List<Address> addresses = r.body();
                    adapter.setItems(addresses);
                    if (addresses.isEmpty()) {
                        showEmpty();
                    } else {
                        showContent(addresses.size());
                    }
                } else {
                    showError(getString(R.string.address_load_error));
                }
            }
            public void onFailure(Call<List<Address>> c, Throwable t) {
                showError(t != null && t.getMessage() != null ? t.getMessage() : getString(R.string.address_load_error));
            }
        });
    }

    private void confirmDelete(Address a) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.address_delete_confirm_title)
                .setMessage(R.string.address_delete_confirm_message)
                .setPositiveButton(R.string.delete, (d, w) -> deleteAddress(a.id))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void deleteAddress(String addressId) {
        AddressesApi api = SupabaseClient.get().create(AddressesApi.class);
        api.delete("eq." + addressId).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) {
                    Toast.makeText(AddressListActivity.this, R.string.address_deleted, Toast.LENGTH_SHORT).show();
                    load();
                } else {
                    Toast.makeText(AddressListActivity.this, R.string.remove_failed, Toast.LENGTH_SHORT).show();
                }
            }
            public void onFailure(Call<Void> c, Throwable t) {
                Toast.makeText(AddressListActivity.this, R.string.remove_failed, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setDefault(Address a) {
        JsonObject body = new JsonObject();
        body.addProperty("p_address_id", a.id);
        SupabaseClient.get().create(RpcApi.class).setDefaultAddress(body).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) {
                    Toast.makeText(AddressListActivity.this, R.string.address_set_default_success, Toast.LENGTH_SHORT).show();
                    load();
                } else {
                    Toast.makeText(AddressListActivity.this, R.string.remove_failed, Toast.LENGTH_SHORT).show();
                }
            }
            public void onFailure(Call<Void> c, Throwable t) {
                Toast.makeText(AddressListActivity.this, R.string.remove_failed, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
