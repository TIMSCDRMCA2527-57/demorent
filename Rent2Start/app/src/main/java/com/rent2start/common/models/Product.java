package com.rent2start.common.models;

import java.util.List;

public class Product {
    public String lender_id;
    public String category_id;
    public String title;
    public String description;
    public Double price_daily;
    public Double price_weekly;
    public Double price_monthly;
    public Double price_quarterly;
    public Double price_half_yearly;
    public Double price_yearly;
    public double deposit_amount;
    public int available_qty;
    public int total_qty;
    public String status;

    // Server-generated fields - not sent on create
    public String id;
    public String suspended_reason;
    public String removed_reason;
    public String created_at;
    public String updated_at;
    public List<ProductImage> images;
}
