package com.rent2start.common.models;

import java.util.List;

public class CartItem {
    public String id;
    public String cart_id;
    public String product_id;
    public String rental_plan;
    public int quantity;
    public String start_at;
    public String end_at;
    public String created_at;
    public String updated_at;

    // Embedded product from PostgREST join: *,product(*)
    public Product product;
}
