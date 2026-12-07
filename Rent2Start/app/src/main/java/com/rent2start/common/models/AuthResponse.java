package com.rent2start.common.models;

public class AuthResponse {
    public String access_token;
    public String refresh_token;
    public String token_type;
    public int expires_in;
    public User user;
}
