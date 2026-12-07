package com.rent2start.network;

import com.google.gson.JsonObject;
import com.rent2start.common.models.Profile;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface ProfilesApi {
    @GET("rest/v1/profiles")
    Call<List<Profile>> getMyProfile(@Query("id") String idFilter, @Query("select") String select);

    @PATCH("rest/v1/profiles")
    Call<Void> updateProfile(@Query("id") String idFilter, @Body Profile profile);

    @POST("rest/v1/rpc/update_my_profile")
    Call<Void> updateMyProfile(@Body JsonObject body);
}
