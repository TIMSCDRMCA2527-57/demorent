package com.rent2start.network;

import com.rent2start.common.models.Product;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.HEAD;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface ProductsApi {
    @GET("rest/v1/products")
    Call<List<Product>> list(
            @Query("id") String id,
            @Query("status") String status,
            @Query("category_id") String categoryId,
            @Query("lender_id") String lenderId,
            @Query("title") String titleIlike,
            @Query("price_daily") String priceFilter,
            @Query("select") String select,
            @Query("limit") Integer limit,
            @Query("offset") Integer offset,
            @Query("order") String order
    );

    @POST("rest/v1/products")
    Call<Product> create(@Body Product product);

    @POST("rest/v1/products")
    Call<Void> createRaw(@Body Product product);

    @PATCH("rest/v1/products")
    Call<Void> update(@Query("id") String idFilter, @Body Product product);

    @DELETE("rest/v1/products")
    Call<Void> delete(@Query("id") String idFilter);
}
