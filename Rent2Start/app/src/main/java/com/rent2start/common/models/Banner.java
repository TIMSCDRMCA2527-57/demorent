package com.rent2start.common.models;

public class Banner {
    public String id;
    public String title;
    public String subtitle;
    public String image_url;
    public String cta_text;
    public String cta_action; // navigate_to_category, navigate_to_product, external_url
    public String cta_value; // category_id, product_id, url
    public int sort_order;
    public boolean active;
    public String start_date;
    public String end_date;
}