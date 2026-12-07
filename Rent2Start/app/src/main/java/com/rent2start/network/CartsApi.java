package com.rent2start.network;

import com.rent2start.common.models.Cart;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface CartsApi {
    @GET("rest/v1/carts")
    Call<List<Cart>> getMyCart(@Query("user_id") String userIdFilter, @Query("select") String select);

    @POST("rest/v1/carts")
    Call<Void> createCart(@Body Cart cart);
}
