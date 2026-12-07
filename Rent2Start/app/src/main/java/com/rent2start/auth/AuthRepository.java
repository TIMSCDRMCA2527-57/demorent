package com.rent2start.auth;

import com.rent2start.common.models.AuthResponse;
import com.rent2start.common.models.Profile;
import com.rent2start.common.models.Role;
import com.rent2start.network.AuthApi;
import com.rent2start.network.ProfilesApi;
import com.rent2start.network.RpcApi;
import com.rent2start.network.SupabaseClient;
import com.rent2start.network.UserRolesApi;

import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AuthRepository {
    public interface Callback<T> { void onSuccess(T result); void onError(String message); }

    private final AuthApi authApi = SupabaseClient.get().create(AuthApi.class);
    private final ProfilesApi profilesApi = SupabaseClient.get().create(ProfilesApi.class);
    private final UserRolesApi rolesApi = SupabaseClient.get().create(UserRolesApi.class);
    private final RpcApi rpcApi = SupabaseClient.get().create(RpcApi.class);

    public void signUp(String email, String password, String fullName, String mobile, Callback<AuthResponse> cb) {
        Map<String, Object> body = new HashMap<>();
        body.put("email", email);
        body.put("password", password);
        Map<String, Object> data = new HashMap<>();
        data.put("full_name", fullName);
        data.put("mobile", mobile);
        body.put("data", data);
        authApi.signup(body).enqueue(wrap(cb));
    }

    public void signIn(String email, String password, Callback<AuthResponse> cb) {
        Map<String, String> body = new HashMap<>();
        body.put("email", email);
        body.put("password", password);
        authApi.signIn(body).enqueue(wrap(cb));
    }

    public void getEmailByMobile(String mobile, Callback<String> cb) {
        JsonObject body = new JsonObject();
        body.addProperty("p_mobile", mobile);
        rpcApi.getEmailByMobile(body).enqueue(new retrofit2.Callback<String>() {
            @Override
            public void onResponse(Call<String> c, Response<String> r) {
                if (r.isSuccessful() && r.body() != null) {
                    cb.onSuccess(r.body());
                } else {
                    cb.onError("Mobile number not found. Please register or use email to log in.");
                }
            }
            @Override
            public void onFailure(Call<String> c, Throwable t) {
                cb.onError(t.getMessage());
            }
        });
    }

    public void refresh(String refreshToken, Callback<AuthResponse> cb) {
        Map<String, String> body = new HashMap<>();
        body.put("refresh_token", refreshToken);
        authApi.refresh(body).enqueue(wrap(cb));
    }

    public void recover(String email, Callback<Void> cb) {
        Map<String, String> body = new HashMap<>();
        body.put("email", email);
        authApi.recover(body).enqueue(new retrofit2.Callback<Void>() {
            public void onResponse(retrofit2.Call<Void> c, retrofit2.Response<Void> r) { if (r.isSuccessful()) cb.onSuccess(null); else cb.onError(friendly(r.code())); }
            public void onFailure(retrofit2.Call<Void> c, Throwable t) { cb.onError(t.getMessage()); }
        });
    }

    public void getProfile(String userId, Callback<List<Profile>> cb) {
        profilesApi.getMyProfile("eq." + userId, "*").enqueue(wrap(cb));
    }

    public void getRoles(String userId, Callback<List<Role>> cb) {
        rolesApi.getMyRoles("eq." + userId, "*").enqueue(wrap(cb));
    }

    private <T> retrofit2.Callback<T> wrap(Callback<T> cb) {
        return new retrofit2.Callback<T>() {
            public void onResponse(retrofit2.Call<T> c, retrofit2.Response<T> r) {
                if (r.isSuccessful() && r.body() != null) cb.onSuccess(r.body());
                else cb.onError(friendly(r.code()));
            }
            public void onFailure(retrofit2.Call<T> c, Throwable t) { cb.onError(t.getMessage()); }
        };
    }

    private String friendly(int code) {
        if (code == 400) return "Invalid email or password.";
        if (code == 401) return "Invalid credentials. If you just registered, please check your email to confirm your account.";
        if (code == 422) return "Account already exists or invalid input.";
        if (code >= 500) return "Server error. Try again later.";
        return "Request failed (" + code + ").";
    }
}
