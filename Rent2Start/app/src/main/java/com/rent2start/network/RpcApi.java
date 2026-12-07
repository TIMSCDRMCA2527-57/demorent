package com.rent2start.network;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;

public interface RpcApi {
    @POST("rest/v1/rpc/quote_order")
    Call<JsonObject> quoteOrder(@Body JsonObject body);

    @POST("rest/v1/rpc/place_order")
    Call<String> placeOrder(@Body JsonObject body);

    @POST("rest/v1/rpc/get_order_tracking")
    Call<JsonObject> getOrderTracking(@Body JsonObject body);

    @POST("rest/v1/rpc/get_email_by_mobile")
    Call<String> getEmailByMobile(@Body JsonObject body);

    @POST("rest/v1/rpc/get_lender_rental_requests")
    Call<JsonArray> getLenderRentalRequests(@Body JsonObject body);

    @POST("rest/v1/rpc/accept_rental_request")
    Call<Void> acceptRentalRequest(@Body JsonObject body);

    @POST("rest/v1/rpc/reject_rental_request")
    Call<Void> rejectRentalRequest(@Body JsonObject body);

    @POST("rest/v1/rpc/get_lender_dashboard_stats")
    Call<JsonObject> getLenderDashboardStats(@Body JsonObject body);

    @POST("rest/v1/rpc/get_lender_application_status")
    Call<JsonObject> getLenderApplicationStatus(@Body JsonObject body);

    @POST("rest/v1/rpc/update_my_profile")
    Call<Void> updateMyProfile(@Body JsonObject body);

    @POST("rest/v1/rpc/set_default_address")
    Call<Void> setDefaultAddress(@Body JsonObject body);

    @POST("rest/v1/rpc/release_reserved_inventory")
    Call<Void> releaseReservedInventory(@Body JsonObject body);
}
