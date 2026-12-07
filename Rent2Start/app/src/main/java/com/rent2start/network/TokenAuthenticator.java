package com.rent2start.network;

import android.content.Context;

import com.rent2start.BuildConfig;
import com.rent2start.auth.SessionManager;
import com.rent2start.common.models.AuthResponse;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.Authenticator;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.Route;
import retrofit2.Call;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class TokenAuthenticator implements Authenticator {
    private static final Object REFRESH_LOCK = new Object();
    private static volatile boolean isRefreshing = false;

    private final Context context;
    private final Retrofit refreshRetrofit;

    public TokenAuthenticator(Context context) {
        this.context = context.getApplicationContext();
        SessionManager.init(this.context);

        OkHttpClient refreshClient = new OkHttpClient.Builder()
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .addInterceptor(new Interceptor() {
                    @Override
                    public Response intercept(Chain chain) throws IOException {
                        Request original = chain.request();
                        Request.Builder builder = original.newBuilder()
                                .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                                .header("Content-Type", "application/json");
                        return chain.proceed(builder.build());
                    }
                })
                .build();

        this.refreshRetrofit = new Retrofit.Builder()
                .baseUrl(BuildConfig.SUPABASE_URL + "/")
                .client(refreshClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
    }

    @Override
    public Request authenticate(Route route, Response response) throws IOException {
        if (responseCount(response) >= 2) {
            return null;
        }

        SessionManager sessionManager = SessionManager.getInstance();
        String refreshToken = sessionManager.getRefreshToken();
        if (refreshToken == null) {
            return null;
        }

        AuthResponse newAuth;
        synchronized (REFRESH_LOCK) {
            String currentAccessToken = sessionManager.getAccessToken();
            if (isRefreshing && currentAccessToken != null) {
                try {
                    REFRESH_LOCK.wait(5000);
                } catch (InterruptedException ignored) {}
                String updatedAccessToken = sessionManager.getAccessToken();
                if (updatedAccessToken != null && !updatedAccessToken.equals(currentAccessToken)) {
                    return response.request().newBuilder()
                            .header("Authorization", "Bearer " + updatedAccessToken)
                            .build();
                }
            }

            isRefreshing = true;
            try {
                newAuth = performRefresh(refreshToken);
            } finally {
                isRefreshing = false;
                REFRESH_LOCK.notifyAll();
            }
        }

        if (newAuth == null || newAuth.access_token == null) {
            handleRefreshFailure();
            return null;
        }

        sessionManager.saveAuthResponse(newAuth);

        return response.request().newBuilder()
                .header("Authorization", "Bearer " + newAuth.access_token)
                .build();
    }

    private AuthResponse performRefresh(String refreshToken) {
        try {
            AuthApi authApi = refreshRetrofit.create(AuthApi.class);
            Map<String, String> body = Collections.singletonMap("refresh_token", refreshToken);
            Call<AuthResponse> call = authApi.refresh(body);
            retrofit2.Response<AuthResponse> response = call.execute();
            if (response.isSuccessful() && response.body() != null) {
                return response.body();
            }
        } catch (IOException e) {
        }
        return null;
    }

    private void handleRefreshFailure() {
        SessionManager.getInstance().clear();
    }

    private int responseCount(Response response) {
        int count = 1;
        while ((response = response.priorResponse()) != null) count++;
        return count;
    }

    interface AuthApi {
        @retrofit2.http.POST("auth/v1/token?grant_type=refresh_token")
        Call<AuthResponse> refresh(@retrofit2.http.Body Map<String, String> body);
    }
}
