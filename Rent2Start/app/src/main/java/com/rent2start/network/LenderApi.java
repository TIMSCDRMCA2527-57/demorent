package com.rent2start.network;

import com.rent2start.common.models.LenderDashboardStats;
import com.rent2start.common.models.RentalRequest;
import com.rent2start.common.models.Transaction;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface LenderApi {
    @GET("rest/v1/rpc/get_lender_dashboard_stats")
    Call<LenderDashboardStats> getDashboardStats(@Query("p_lender_id") String lenderId);

    @GET("rest/v1/rpc/get_lender_rental_requests")
    Call<List<RentalRequest>> getRentalRequests(
            @Query("p_lender_id") String lenderId,
            @Query("p_status") String status,
            @Query("p_limit") Integer limit,
            @Query("p_offset") Integer offset
    );

    @GET("rest/v1/rpc/get_lender_transactions")
    Call<List<Transaction>> getTransactions(
            @Query("p_lender_id") String lenderId,
            @Query("p_status") String status,
            @Query("p_limit") Integer limit,
            @Query("p_offset") Integer offset
    );

    @POST("rest/v1/rpc/accept_rental_request")
    Call<Void> acceptRentalRequest(@Body AcceptRequestBody body);

    @POST("rest/v1/rpc/reject_rental_request")
    Call<Void> rejectRentalRequest(@Body RejectRequestBody body);

    class AcceptRequestBody {
        public String p_request_id;
        public String p_lender_id;
    }

    class RejectRequestBody {
        public String p_request_id;
        public String p_lender_id;
        public String p_reason;
    }
}