package com.rent2start.common.models;

import com.google.gson.JsonObject;

public class AdminApplication {
    public String id;
    public String user_id;
    public String full_name;
    public String phone;
    public String avatar_url;
    public String requested_role;
    public String status;
    public JsonObject notes;
    public String created_at;
    public String reviewed_at;
}