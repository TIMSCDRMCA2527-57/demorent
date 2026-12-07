package com.rent2start.repositories;

import com.rent2start.common.models.Product;
import com.rent2start.network.ProductsApi;
import com.rent2start.network.SupabaseClient;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProductRepository {
    private final ProductsApi api;

    public ProductRepository() {
        this.api = SupabaseClient.get().create(ProductsApi.class);
    }

    public interface ProductCallback {
        void onSuccess(List<Product> products);
        void onError(String message);
    }

    public interface SingleProductCallback {
        void onSuccess(Product product);
        void onError(String message);
    }

    public void getProductById(String productId, SingleProductCallback callback) {
        api.list("eq." + productId, null, null, null, null, null, "*,product_images(*)", Integer.valueOf(1), Integer.valueOf(0), null)
                .enqueue(new Callback<List<Product>>() {
                    public void onResponse(Call<List<Product>> c, Response<List<Product>> r) {
                        if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                            callback.onSuccess(r.body().get(0));
                        } else {
                            callback.onError("Product not found");
                        }
                    }
                    public void onFailure(Call<List<Product>> c, Throwable t) {
                        callback.onError(t.getMessage());
                    }
                });
    }

    public void getActiveProducts(ProductCallback callback, Integer limit, Integer offset) {
        api.list(null, "eq.ACTIVE", null, null, null, null, "*,product_images(*)", limit, offset, "created_at.desc")
                .enqueue(new Callback<List<Product>>() {
                    public void onResponse(Call<List<Product>> c, Response<List<Product>> r) {
                        if (r.isSuccessful() && r.body() != null) {
                            callback.onSuccess(r.body());
                        } else {
                            callback.onError("Failed to load products");
                        }
                    }
                    public void onFailure(Call<List<Product>> c, Throwable t) {
                        callback.onError(t.getMessage());
                    }
                });
    }
}
