package com.rent2start.common.models;

public class WishlistItem {
    public String id;
    public String user_id;
    public String product_id;
    public String created_at;
    public Product product; // Embedded product object from join
}