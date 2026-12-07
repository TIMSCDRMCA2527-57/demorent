package com.rent2start.repositories;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.rent2start.network.RpcApi;
import com.rent2start.network.SupabaseClient;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class OrderRepository {
    private final RpcApi api;

    public OrderRepository() {
        this.api = SupabaseClient.get().create(RpcApi.class);
    }

    public interface QuoteCallback {
        void onSuccess(JsonObject quote);
        void onError(String message);
    }

    public interface OrderCallback {
        void onSuccess(String orderId);
        void onError(String message);
    }

    public void getQuote(JsonArray items, String addressId, QuoteCallback callback) {
        JsonObject body = new JsonObject();
        body.add("p_items", items);
        body.addProperty("p_address_id", addressId);
        api.quoteOrder(body).enqueue(new Callback<JsonObject>() {
            public void onResponse(Call<JsonObject> c, Response<JsonObject> r) {
                if (r.isSuccessful() && r.body() != null) {
                    callback.onSuccess(r.body());
                } else {
                    callback.onError("Quote failed");
                }
            }
            public void onFailure(Call<JsonObject> c, Throwable t) {
                callback.onError(t.getMessage());
            }
        });
    }

    public void placeOrder(String idempotencyKey, JsonArray items, String addressId,
                           String paymentMethod, String contactNumber, OrderCallback callback) {
        JsonObject body = new JsonObject();
        body.addProperty("p_idempotency_key", idempotencyKey);
        body.add("p_items", items);
        body.addProperty("p_address_id", addressId);
        body.addProperty("p_payment_method", paymentMethod);
        body.addProperty("p_contact_number", contactNumber);
        api.placeOrder(body).enqueue(new Callback<String>() {
            public void onResponse(Call<String> c, Response<String> r) {
                if (r.isSuccessful() && r.body() != null) {
                    callback.onSuccess(r.body());
                } else {
                    callback.onError("Order failed");
                }
            }
            public void onFailure(Call<String> c, Throwable t) {
                callback.onError(t.getMessage());
            }
        });
    }
}
