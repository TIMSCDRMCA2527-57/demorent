package com.rent2start.network;

import com.rent2start.common.models.CartItem;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface CartItemsApi {
    @GET("rest/v1/cart_items")
    Call<List<CartItem>> list(@Query("cart_id") String cartIdFilter, @Query("select") String select);

    @POST("rest/v1/cart_items")
    Call<Void> add(@Body CartItem item);

    @PATCH("rest/v1/cart_items")
    Call<Void> update(@Query("id") String itemId, @Body CartItem item);
    @DELETE("rest/v1/cart_items")
    Call<Void> remove(@Query("id") String itemId);
}
