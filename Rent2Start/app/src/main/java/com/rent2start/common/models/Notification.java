package com.rent2start.common.models;

public class Notification {
    public String id;
    public String user_id;
    public String title;
    public String message;
    public String type; // order_update, payment, delivery, promotion, etc.
    public String reference_id; // order_id, rental_id, etc.
    public boolean read;
    public String created_at;
}