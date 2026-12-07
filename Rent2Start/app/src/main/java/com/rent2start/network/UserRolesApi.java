package com.rent2start.network;

import com.rent2start.common.models.Role;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

public interface UserRolesApi {
    @GET("rest/v1/user_roles")
    Call<List<Role>> getMyRoles(@Query("user_id") String userIdFilter, @Query("select") String select);
}
