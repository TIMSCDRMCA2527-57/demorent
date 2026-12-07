package com.rent2start.network;

import com.google.gson.JsonObject;
import com.rent2start.common.models.AdminApplication;
import com.rent2start.common.models.UserRole;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface AdminApi {
    @GET("rest/v1/rpc/admin_list_role_applications")
    Call<List<AdminApplication>> listApplications(
            @Query("p_status") String status,
            @Query("p_search") String search,
            @Query("p_limit") Integer limit,
            @Query("p_offset") Integer offset
    );

    @POST("rest/v1/rpc/admin_review_role_application")
    Call<Void> reviewApplication(@Body JsonObject body);

    @GET("rest/v1/rpc/is_admin")
    Call<Boolean> isAdmin();

    // ── Role management (migration 41) ──────────────────────────────

    @POST("rest/v1/rpc/admin_assign_role")
    Call<JsonObject> assignRole(@Body JsonObject body);

    @POST("rest/v1/rpc/admin_revoke_role")
    Call<JsonObject> revokeRole(@Body JsonObject body);

    @GET("rest/v1/rpc/admin_list_user_roles")
    Call<List<UserRole>> listUserRoles(@Query("p_user_id") String userId);

    @GET("rest/v1/rpc/admin_list_all_roles")
    Call<List<UserRole>> listAllRoles(
            @Query("p_status") String status,
            @Query("p_search") String search,
            @Query("p_limit") Integer limit,
            @Query("p_offset") Integer offset
    );
}