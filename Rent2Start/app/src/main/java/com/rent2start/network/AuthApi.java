package com.rent2start.network;

import com.rent2start.common.models.AuthResponse;

import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;
import retrofit2.http.PUT;

public interface AuthApi {
    @POST("auth/v1/signup")
    Call<AuthResponse> signup(@Body Map<String, Object> body);

    @POST("auth/v1/token?grant_type=password")
    Call<AuthResponse> signIn(@Body Map<String, String> body);

    @POST("auth/v1/token?grant_type=refresh_token")
    Call<AuthResponse> refresh(@Body Map<String, String> body);

    @POST("auth/v1/logout")
    Call<Void> logout(@retrofit2.http.Header("Authorization") String bearer);

    @POST("auth/v1/recover")
    Call<Void> recover(@Body Map<String, String> body);

    @PUT("auth/v1/user")
    Call<AuthResponse> updateUser(@Body Map<String, Object> body);
}
