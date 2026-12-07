package com.rent2start.network;

import com.rent2start.common.models.WishlistItem;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface WishlistApi {
    @GET("rest/v1/wishlists")
    Call<List<WishlistItem>> getWishlist(@Query("user_id") String userId, @Query("select") String select);

    @POST("rest/v1/wishlists")
    Call<Void> addToWishlist(@Body WishlistItem item);

    @DELETE("rest/v1/wishlists")
    Call<Void> removeFromWishlist(@Query("user_id") String userId, @Query("product_id") String productId);
}