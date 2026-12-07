package com.rent2start.network;

import com.rent2start.common.models.OrderItem;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

public interface OrderItemsApi {
    @GET("rest/v1/order_items")
    Call<List<OrderItem>> list(@Query("order_id") String orderIdFilter, @Query("select") String select, @Query("order") String order);
}
