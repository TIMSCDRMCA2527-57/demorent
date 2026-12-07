package com.rent2start.repositories;

import com.rent2start.common.models.Cart;
import com.rent2start.common.models.CartItem;
import com.rent2start.network.CartItemsApi;
import com.rent2start.network.CartsApi;
import com.rent2start.network.SupabaseClient;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CartRepository {
    private final CartsApi cartsApi;
    private final CartItemsApi itemsApi;

    public CartRepository() {
        this.cartsApi = SupabaseClient.get().create(CartsApi.class);
        this.itemsApi = SupabaseClient.get().create(CartItemsApi.class);
    }

    public interface CartCallback {
        void onSuccess(Cart cart);
        void onError(String message);
    }

    public interface CartItemsCallback {
        void onSuccess(List<CartItem> items);
        void onError(String message);
    }

    public interface VoidCallback {
        void onSuccess();
        void onError(String message);
    }

    public void getOrCreateCart(String userId, CartCallback callback) {
        cartsApi.getMyCart("eq." + userId, "*").enqueue(new Callback<List<Cart>>() {
            public void onResponse(Call<List<Cart>> c, Response<List<Cart>> r) {
                if (r.isSuccessful() && r.body() != null && !r.body().isEmpty()) {
                    callback.onSuccess(r.body().get(0));
                } else {
                    Cart cart = new Cart();
                    cart.user_id = userId;
                    cartsApi.createCart(cart).enqueue(new Callback<Void>() {
                        public void onResponse(Call<Void> cc, Response<Void> rr) {
                            if (rr.isSuccessful()) {
                                cartsApi.getMyCart("eq." + userId, "*").enqueue(new Callback<List<Cart>>() {
                                    public void onResponse(Call<List<Cart>> c2, Response<List<Cart>> r2) {
                                        if (r2.isSuccessful() && r2.body() != null && !r2.body().isEmpty()) {
                                            callback.onSuccess(r2.body().get(0));
                                        } else {
                                            callback.onError("Failed to create cart");
                                        }
                                    }
                                    public void onFailure(Call<List<Cart>> c2, Throwable t2) {
                                        callback.onError(t2.getMessage());
                                    }
                                });
                            } else {
                                callback.onError("Failed to create cart");
                            }
                        }
                        public void onFailure(Call<Void> cc, Throwable t) {
                            callback.onError(t.getMessage());
                        }
                    });
                }
            }
            public void onFailure(Call<List<Cart>> c, Throwable t) {
                callback.onError(t.getMessage());
            }
        });
    }

    public void getCartItems(String cartId, CartItemsCallback callback) {
        itemsApi.list("eq." + cartId, "*").enqueue(new Callback<List<CartItem>>() {
            public void onResponse(Call<List<CartItem>> c, Response<List<CartItem>> r) {
                if (r.isSuccessful() && r.body() != null) {
                    callback.onSuccess(r.body());
                } else {
                    callback.onError("Failed to load cart items");
                }
            }
            public void onFailure(Call<List<CartItem>> c, Throwable t) {
                callback.onError(t.getMessage());
            }
        });
    }

    public void addItem(CartItem item, VoidCallback callback) {
        itemsApi.add(item).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) callback.onSuccess();
                else callback.onError("Failed to add item");
            }
            public void onFailure(Call<Void> c, Throwable t) {
                callback.onError(t.getMessage());
            }
        });
    }

    public void updateItem(String itemId, CartItem item, VoidCallback callback) {
        itemsApi.update(itemId, item).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) callback.onSuccess();
                else callback.onError("Failed to update item");
            }
            public void onFailure(Call<Void> c, Throwable t) {
                callback.onError(t.getMessage());
            }
        });
    }

    public void removeItem(String itemId, VoidCallback callback) {
        itemsApi.remove(itemId).enqueue(new Callback<Void>() {
            public void onResponse(Call<Void> c, Response<Void> r) {
                if (r.isSuccessful()) callback.onSuccess();
                else callback.onError("Failed to remove item");
            }
            public void onFailure(Call<Void> c, Throwable t) {
                callback.onError(t.getMessage());
            }
        });
    }
}
