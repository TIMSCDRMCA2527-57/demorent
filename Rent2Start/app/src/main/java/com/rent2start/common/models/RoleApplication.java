package com.rent2start.common.models;

import com.google.gson.JsonObject;

public class RoleApplication {
    public String id;
    public String user_id;
    public String requested_role;
    public String status;
    public JsonObject notes;
    public String reviewed_by;
    public String reviewed_at;
    public String created_at;
}