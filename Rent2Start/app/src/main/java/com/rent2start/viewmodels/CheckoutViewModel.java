package com.rent2start.viewmodels;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.rent2start.repositories.OrderRepository;

public class CheckoutViewModel extends ViewModel {
    private final OrderRepository orderRepository = new OrderRepository();
    private final MutableLiveData<JsonObject> quote = new MutableLiveData<>();
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> orderId = new MutableLiveData<>();

    public LiveData<JsonObject> getQuote() { return quote; }
    public LiveData<String> getError() { return error; }
    public LiveData<Boolean> getLoading() { return loading; }
    public LiveData<String> getOrderId() { return orderId; }

    public void fetchQuote(JsonArray items, String addressId) {
        loading.setValue(true);
        error.setValue(null);
        orderRepository.getQuote(items, addressId, new OrderRepository.QuoteCallback() {
            public void onSuccess(JsonObject q) {
                quote.setValue(q);
                loading.setValue(false);
            }
            public void onError(String message) {
                error.setValue(message);
                loading.setValue(false);
            }
        });
    }

    public void placeOrder(String idempotencyKey, JsonArray items, String addressId,
                           String paymentMethod, String contactNumber) {
        loading.setValue(true);
        error.setValue(null);
        orderRepository.placeOrder(idempotencyKey, items, addressId, paymentMethod, contactNumber,
                new OrderRepository.OrderCallback() {
            public void onSuccess(String oid) {
                orderId.setValue(oid);
                loading.setValue(false);
            }
            public void onError(String message) {
                error.setValue(message);
                loading.setValue(false);
            }
        });
    }
}
