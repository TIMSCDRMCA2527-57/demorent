package com.rent2start.common.models;

import com.google.gson.annotations.SerializedName;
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
    public double deliveryCharge = 200;
    public double platformFee = 20;
    public double expressFee = 0;
    @SerializedName("express_delivery")
    public boolean expressDelivery = false;
    public String deliveryDate;
    public List<OrderItem> items;
}
