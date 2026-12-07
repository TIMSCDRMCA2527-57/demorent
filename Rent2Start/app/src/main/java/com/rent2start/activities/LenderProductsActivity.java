package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Product;
import com.rent2start.lender.adapters.LenderProductAdapter;
import com.rent2start.network.ProductsApi;
import com.rent2start.network.SupabaseClient;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LenderProductsActivity extends AppCompatActivity implements LenderProductAdapter.OnProductActionListener {
    private RecyclerView recyclerView;
    private LenderProductAdapter adapter;
    private String userId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lender_products);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        userId = SessionManager.getInstance().getUserId();
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new LenderProductAdapter(this, this);
        recyclerView.setAdapter(adapter);

        findViewById(R.id.fabAddProduct).setOnClickListener(v ->
            startActivity(new Intent(this, AddProductActivity.class)));

        loadProducts();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null) loadProducts();
    }

    private void loadProducts() {
        String currentUserId = SessionManager.getInstance().getUserId();
        android.util.Log.d("LenderProducts", "loadProducts: userId=" + userId + ", currentUserId=" + currentUserId);
        
        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.list(null, null, null, "eq." + userId, null, null, "*,product_images(*)", Integer.valueOf(50), Integer.valueOf(0), "created_at.desc").enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                android.util.Log.d("LenderProducts", "Products response: code=" + response.code() + ", body=" + (response.body() != null ? response.body().size() : "null"));
                if (response.isSuccessful() && response.body() != null) {
                    adapter.setItems(response.body());
                    android.util.Log.d("LenderProducts", "Set " + response.body().size() + " products to adapter");
                }
            }
            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
                android.util.Log.e("LenderProducts", "Products load failed", t);
                Toast.makeText(LenderProductsActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onEdit(Product product) {
        Intent i = new Intent(this, EditProductActivity.class);
        i.putExtra("product_id", product.id);
        startActivity(i);
    }

    @Override
    public void onToggle(Product product) {
        String newStatus = "ACTIVE".equals(product.status) ? "UNAVAILABLE" : "ACTIVE";
        Product patch = new Product();
        patch.status = newStatus;
        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.update("eq." + product.id, patch).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) {
                    Toast.makeText(LenderProductsActivity.this, R.string.product_status_updated, Toast.LENGTH_SHORT).show();
                    loadProducts();
                } else {
                    Toast.makeText(LenderProductsActivity.this, "Update failed", Toast.LENGTH_SHORT).show();
                }
            }
            public void onFailure(Call<Void> c, Throwable t) {
                Toast.makeText(LenderProductsActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onMoreOptions(Product product) {
        new AlertDialog.Builder(this)
                .setTitle("Product options")
                .setItems(new String[]{"Edit", "Delete"}, (d, which) -> {
                    if (which == 0) onEdit(product);
                    else confirmDelete(product);
                })
                .show();
    }

    private void confirmDelete(Product product) {
        new AlertDialog.Builder(this)
                .setTitle("Delete product?")
                .setMessage("This will permanently remove the product from the marketplace.")
                .setPositiveButton("Delete", (d, w) -> deleteProduct(product))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteProduct(Product product) {
        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        api.delete("eq." + product.id).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) {
                    Toast.makeText(LenderProductsActivity.this, R.string.product_deleted, Toast.LENGTH_SHORT).show();
                    loadProducts();
                } else {
                    String body = readBody(r);
                    Toast.makeText(LenderProductsActivity.this, "Delete failed: " + r.code(), Toast.LENGTH_SHORT).show();
                    Log.e("LenderProducts", "Delete failed: " + r.code() + " " + body);
                }
            }

            @Override
            public void onFailure(Call<Void> c, Throwable t) {
                Toast.makeText(LenderProductsActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                Log.e("LenderProducts", "Delete error", t);
            }
        });
    }

    private String readBody(Response<?> r) {
        try { return r.errorBody() != null ? r.errorBody().string() : ""; }
        catch (Exception e) { return ""; }
    }
}