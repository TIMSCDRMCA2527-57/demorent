package com.rent2start.auth;

import com.rent2start.common.models.Role;
import com.rent2start.network.SupabaseClient;
import com.rent2start.network.UserRolesApi;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RoleManager {
    public interface Callback { void onRoles(List<String> roles); void onError(String msg); }

    public static void loadRoles(String userId, Callback cb) {
        UserRolesApi api = SupabaseClient.get().create(UserRolesApi.class);
        api.getMyRoles("eq." + userId, "role,active").enqueue(new retrofit2.Callback<List<Role>>() {
            public void onResponse(retrofit2.Call<List<Role>> c, retrofit2.Response<List<Role>> r) {
                List<String> roles = new ArrayList<>();
                if (r.isSuccessful() && r.body() != null) {
                    for (Role role : r.body()) if (role.active) roles.add(role.role);
                }
                cb.onRoles(roles);
            }
            public void onFailure(retrofit2.Call<List<Role>> c, Throwable t) {
                cb.onError(t.getMessage());
            }
        });
    }

    public static boolean isAdmin(List<String> roles) { return roles.contains("ADMIN"); }
    public static boolean isLender(List<String> roles) { return roles.contains("LENDER"); }
    public static boolean isRenter(List<String> roles) { return roles.contains("RENTER"); }
}
