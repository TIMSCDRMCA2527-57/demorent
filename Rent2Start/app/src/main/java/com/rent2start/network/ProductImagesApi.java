package com.rent2start.network;

import com.rent2start.common.models.ProductImage;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface ProductImagesApi {
    @GET("rest/v1/product_images")
    Call<List<ProductImage>> list(@Query("product_id") String productIdFilter, @Query("select") String select);

    @POST("rest/v1/product_images")
    Call<ProductImage> add(@Body ProductImage image);
}