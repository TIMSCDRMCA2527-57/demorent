package com.rent2start.network;

import android.content.Context;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import com.rent2start.BuildConfig;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import java.util.concurrent.TimeUnit;

public final class SupabaseClient {
    private static final String BASE_URL = BuildConfig.SUPABASE_URL + "/";
    private static Retrofit retrofit;
    private static OkHttpClient okHttpClient;
    private static Context appContext;

    private static final int CONNECT_TIMEOUT_SECONDS = 15;
    private static final int READ_TIMEOUT_SECONDS = 30;
    private static final int WRITE_TIMEOUT_SECONDS = 30;

    private SupabaseClient() {}

    public static void init(Context context) {
        appContext = context.getApplicationContext();
    }

    public static OkHttpClient getOkHttpClient() {
        if (okHttpClient == null) {
            if (appContext == null) {
                throw new IllegalStateException("SupabaseClient.init(Context) must be called before getOkHttpClient()");
            }
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(BuildConfig.DEBUG ? HttpLoggingInterceptor.Level.HEADERS : HttpLoggingInterceptor.Level.NONE);

            okHttpClient = new OkHttpClient.Builder()
                    .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .addInterceptor(logging)
                    .addInterceptor(new AuthInterceptor())
                    .authenticator(new TokenAuthenticator(appContext))
                    .build();
        }
        return okHttpClient;
    }

    public static Retrofit get() {
        if (retrofit == null) {
            if (appContext == null) {
                throw new IllegalStateException("SupabaseClient.init(Context) must be called before get()");
            }
            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(getOkHttpClient())
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit;
    }
}
