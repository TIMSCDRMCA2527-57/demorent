package com.rent2start.common.models;

public class Transaction {
    public String id;
    public String order_id;
    public String product_id;
    public String product_title;
    public String renter_id;
    public String renter_name;
    public double amount;
    public double platform_fee;
    public double lender_amount;
    public String status; // PENDING, COMPLETED, FAILED, REFUNDED
    public String payment_method;
    public String payout_status; // PENDING, PROCESSING, PAID, FAILED
    public String payout_date;
    public String created_at;
    public String completed_at;
}