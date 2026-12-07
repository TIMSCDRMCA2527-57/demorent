package com.rent2start.network;

import com.rent2start.common.models.Address;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.DELETE;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface AddressesApi {
    @GET("rest/v1/addresses")
    Call<List<Address>> list(@Query("user_id") String userIdFilter, @Query("select") String select);

    @POST("rest/v1/addresses")
    Call<Void> add(@Body Address address);

    @PATCH("rest/v1/addresses")
    Call<Void> update(@Query("id") String idFilter, @Body Address address);

    @DELETE("rest/v1/addresses")
    Call<Void> delete(@Query("id") String idFilter);
}
