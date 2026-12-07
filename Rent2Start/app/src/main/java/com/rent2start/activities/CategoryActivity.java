package com.rent2start.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.rent2start.R;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.Product;
import com.rent2start.common.models.WishlistItem;
import com.rent2start.network.ProductsApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.network.WishlistApi;
import com.rent2start.renter.adapters.ProductAdapter;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CategoryActivity extends AppCompatActivity {
    private RecyclerView recyclerView;
    private ProductAdapter adapter;
    private String categoryId;
    private String categoryName;
    private final Set<String> wishlistIds = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_category);
        SessionManager.init(getApplicationContext());
        SupabaseClient.init(getApplicationContext());

        categoryId = getIntent().getStringExtra("category_id");
        categoryName = getIntent().getStringExtra("category_name");

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(categoryName != null ? categoryName : getString(R.string.categories_title));
        toolbar.setNavigationOnClickListener(v -> finish());

        recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new GridLayoutManager(this, 2));
        adapter = new ProductAdapter(
                this::navigateToProductDetails,
                (product, inWishlist) -> toggleWishlist(product, inWishlist)
        );
        recyclerView.setAdapter(adapter);

        loadWishlist();
        loadProducts();
    }

    private void loadProducts() {
        ProductsApi api = SupabaseClient.get().create(ProductsApi.class);
        String categoryFilter = categoryId != null ? "eq." + categoryId : null;
        api.list(null, "eq.ACTIVE", categoryFilter, null, null, null, "*,product_images(*)", Integer.valueOf(50), Integer.valueOf(0), "created_at.desc").enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    adapter.setItems(response.body());
                }
            }
            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) { }
        });
    }

    private void loadWishlist() {
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) return;
        WishlistApi api = SupabaseClient.get().create(WishlistApi.class);
        api.getWishlist("eq." + userId, "product_id").enqueue(new Callback<List<WishlistItem>>() {
            public void onResponse(Call<List<WishlistItem>> c, Response<List<WishlistItem>> r) {
                if (r.isSuccessful() && r.body() != null) {
                    wishlistIds.clear();
                    for (WishlistItem item : r.body()) if (item.product_id != null) wishlistIds.add(item.product_id);
                    adapter.setWishlistIds(wishlistIds);
                }
            }
            public void onFailure(Call<List<WishlistItem>> c, Throwable t) {}
        });
    }

    private void navigateToProductDetails(Product product) {
        Intent i = new Intent(this, ProductDetailsActivity.class);
        i.putExtra("product_id", product.id);
        startActivity(i);
    }

    private void toggleWishlist(Product product, boolean currentlyInWishlist) {
        String userId = SessionManager.getInstance().getUserId();
        if (userId == null) return;
        WishlistApi api = SupabaseClient.get().create(WishlistApi.class);
        if (currentlyInWishlist) {
            api.removeFromWishlist("eq." + userId, "eq." + product.id).enqueue(new Callback<Void>() {
                public void onResponse(Call<Void> c, Response<Void> r) {
                    wishlistIds.remove(product.id);
                    adapter.setWishlistIds(wishlistIds);
                    Toast.makeText(CategoryActivity.this, R.string.removed_from_wishlist, Toast.LENGTH_SHORT).show();
                }
                public void onFailure(Call<Void> c, Throwable t) {}
            });
        } else {
            WishlistItem item = new WishlistItem();
            item.user_id = userId;
            item.product_id = product.id;
            api.addToWishlist(item).enqueue(new Callback<Void>() {
                public void onResponse(Call<Void> c, Response<Void> r) {
                    wishlistIds.add(product.id);
                    adapter.setWishlistIds(wishlistIds);
                    Toast.makeText(CategoryActivity.this, R.string.added_to_wishlist, Toast.LENGTH_SHORT).show();
                }
                public void onFailure(Call<Void> c, Throwable t) {}
            });
        }
    }
}