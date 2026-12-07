package com.rent2start.network;

import com.google.gson.JsonObject;
import com.rent2start.common.models.RoleApplication;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;

public interface LenderApplicationApi {
    @GET("rest/v1/rpc/get_lender_application_status")
    Call<JsonObject> getStatus();

    @POST("rest/v1/role_applications")
    Call<Void> submit(@Body RoleApplication application);
}