package com.rent2start.common.models;

public class RentalRequest {
    public String id;
    public String order_id;
    public String product_id;
    public String lender_id;
    public String renter_id;
    public String renter_name;
    public String renter_phone;
    public String renter_avatar_url;
    public String product_title;
    public String product_image_url;
    public String start_at;
    public String end_at;
    public String rental_plan;
    public double unit_price;
    public double deposit;
    public int quantity;
    public String status; // PENDING, ACCEPTED, REJECTED, CANCELLED, COMPLETED
    public String created_at;
    public String updated_at;
}