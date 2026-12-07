package com.rent2start.common.models;

import java.util.List;

public class Order {
    public String id;
    public String user_id;
    public String address_id;
    public String payment_method;
    public String status;
    public String payment_status;
    public String contact_number;
    public String created_at;
    public double deliveryCharge;
    public double platformFee;
    public double expressFee;
    public String deliveryDate;
    public List<OrderItem> items;
}
