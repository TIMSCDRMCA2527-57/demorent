package com.rent2start.auth;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import com.rent2start.common.models.AuthResponse;

import java.security.GeneralSecurityException;
import java.io.IOException;

public class SessionManager {
    private static SessionManager instance;
    private final SharedPreferences prefs;
    private final boolean encrypted;

    private static final String KEY_ACCESS_TOKEN = "access_token";
    private static final String KEY_REFRESH_TOKEN = "refresh_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_EXPIRES_AT = "expires_at";

    private SessionManager(Context context) {
        SharedPreferences p;
        boolean enc;
        try {
            p = EncryptedSharedPreferences.create(
                    context,
                    "rent2start_session",
                    new MasterKey.Builder(context)
                            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                            .build(),
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            );
            enc = true;
        } catch (GeneralSecurityException | IOException e) {
            p = context.getSharedPreferences("rent2start_session_fallback", Context.MODE_PRIVATE);
            enc = false;
        }
        this.prefs = p;
        this.encrypted = enc;
    }

    public static void init(Context context) {
        if (instance == null) instance = new SessionManager(context.getApplicationContext());
    }

    public static SessionManager getInstance() {
        if (instance == null) throw new IllegalStateException("SessionManager not initialized");
        return instance;
    }

    public void setAccessToken(String token) { prefs.edit().putString(KEY_ACCESS_TOKEN, token).apply(); }
    public String getAccessToken() { return prefs.getString(KEY_ACCESS_TOKEN, null); }

    public void setRefreshToken(String token) { prefs.edit().putString(KEY_REFRESH_TOKEN, token).apply(); }
    public String getRefreshToken() { return prefs.getString(KEY_REFRESH_TOKEN, null); }

    public void setUserId(String id) { prefs.edit().putString(KEY_USER_ID, id).apply(); }
    public String getUserId() { return prefs.getString(KEY_USER_ID, null); }

    public void setEmail(String email) { prefs.edit().putString(KEY_EMAIL, email).apply(); }
    public String getEmail() { return prefs.getString(KEY_EMAIL, null); }

    public void setExpiresAt(long expiresAt) { prefs.edit().putLong(KEY_EXPIRES_AT, expiresAt).apply(); }
    public long getExpiresAt() { return prefs.getLong(KEY_EXPIRES_AT, 0L); }

    public boolean isAccessTokenExpired() {
        long expiresAt = getExpiresAt();
        if (expiresAt == 0) return true;
        return System.currentTimeMillis() >= expiresAt - 30000;
    }

    public boolean isLoggedIn() {
        String accessToken = getAccessToken();
        if (accessToken == null) return false;
        return !isAccessTokenExpired();
    }

    public boolean hasValidTokens() {
        return getAccessToken() != null && getRefreshToken() != null;
    }

    public void clear() { prefs.edit().clear().apply(); }

    public void saveAuthResponse(AuthResponse r) {
        setAccessToken(r.access_token);
        setRefreshToken(r.refresh_token);
        if (r.user != null) {
            setUserId(r.user.id);
            setEmail(r.user.email);
        }
        long expiresAt = System.currentTimeMillis() + ((long) r.expires_in * 1000);
        setExpiresAt(expiresAt);
    }
}
