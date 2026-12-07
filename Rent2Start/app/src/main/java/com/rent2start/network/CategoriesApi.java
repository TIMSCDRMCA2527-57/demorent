package com.rent2start.network;

import com.rent2start.common.models.Category;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

public interface CategoriesApi {
    @GET("rest/v1/categories")
    Call<List<Category>> list(@Query("active") String active, @Query("select") String select, @Query("order") String order);
}
