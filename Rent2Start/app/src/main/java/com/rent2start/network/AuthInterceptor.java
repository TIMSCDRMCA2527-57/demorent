package com.rent2start.network;

import com.rent2start.BuildConfig;
import com.rent2start.auth.SessionManager;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.MultipartBody;
import okhttp3.Request;
import okhttp3.Response;

public class AuthInterceptor implements Interceptor {
    private static final String[] AUTH_PATHS = {
            "/auth/v1/signup",
            "/auth/v1/token",
            "/auth/v1/recover"
    };

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request original = chain.request();
        String path = original.url().encodedPath();

        Request.Builder builder = original.newBuilder()
                .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                .header("Prefer", "return=representation");

        // Only default to a JSON content type when the caller did not set one and
        // the body is not multipart. File uploads set their own Content-Type
        // (e.g. image/jpeg) and multipart bodies carry a boundary, so overriding
        // either here would corrupt the request and the server rejects the upload.
        boolean hasContentType = original.header("Content-Type") != null;
        if (!hasContentType && !(original.body() instanceof MultipartBody)) {
            builder.header("Content-Type", "application/json");
        }

        // Skip Authorization header for public auth endpoints (signup, login, recover).
        // logout and user-update pass/carry their own Authorization headers.
        boolean isAuthEndpoint = false;
        for (String authPath : AUTH_PATHS) {
            if (path != null && path.contains(authPath)) {
                isAuthEndpoint = true;
                break;
            }
        }

        // Extra safety: also skip if path ends with any auth path
        if (!isAuthEndpoint && path != null) {
            for (String authPath : AUTH_PATHS) {
                if (path.endsWith(authPath)) {
                    isAuthEndpoint = true;
                    break;
                }
            }
        }

        if (!isAuthEndpoint) {
            try {
                String token = SessionManager.getInstance().getAccessToken();
                if (token != null && !token.isEmpty()) {
                    builder.header("Authorization", "Bearer " + token);
                }
            } catch (IllegalStateException ignored) {
                // SessionManager not initialized yet - skip auth header
            }
        }

        return chain.proceed(builder.build());
    }
}
