package com.rent2start.network;

import com.rent2start.common.models.Order;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

public interface OrdersApi {
    @GET("rest/v1/orders")
    Call<List<Order>> list(@Query("and") String andFilter, @Query("select") String select, @Query("order") String order);
}
