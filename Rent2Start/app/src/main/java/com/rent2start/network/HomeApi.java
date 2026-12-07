package com.rent2start.network;

import com.rent2start.common.models.Banner;
import com.rent2start.common.models.Category;
import com.rent2start.common.models.Notification;
import com.rent2start.common.models.Product;
import com.rent2start.common.models.StarterKit;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

public interface HomeApi {
    @GET("rest/v1/banners")
    Call<List<Banner>> getBanners(@Query("active") String active, @Query("select") String select, @Query("order") String order);

    @GET("rest/v1/categories")
    Call<List<Category>> getCategories(@Query("active") String active, @Query("select") String select, @Query("order") String order);

    @GET("rest/v1/products")
    Call<List<Product>> getPopularRentals(@Query("status") String status, @Query("select") String select, @Query("limit") Integer limit, @Query("order") String order);

    @GET("rest/v1/products")
    Call<List<Product>> getStarterKits(@Query("category_id") String categoryId, @Query("status") String status, @Query("select") String select, @Query("limit") Integer limit, @Query("order") String order);

    @GET("rest/v1/products")
    Call<List<Product>> getRecentlyAdded(@Query("status") String status, @Query("select") String select, @Query("limit") Integer limit, @Query("order") String order);

    @GET("rest/v1/notifications")
    Call<List<Notification>> getNotifications(@Query("user_id") String userId, @Query("select") String select, @Query("order") String order, @Query("limit") Integer limit);
}