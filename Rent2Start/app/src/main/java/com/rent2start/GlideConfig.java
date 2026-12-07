package com.rent2start;

import android.content.Context;

import com.bumptech.glide.Glide;
import com.bumptech.glide.GlideBuilder;
import com.bumptech.glide.annotation.GlideModule;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.module.AppGlideModule;
import com.bumptech.glide.integration.okhttp3.OkHttpUrlLoader;
import com.rent2start.network.SupabaseClient;

import java.io.InputStream;

import okhttp3.OkHttpClient;

@GlideModule
public final class GlideConfig extends AppGlideModule {

    @Override
    public void registerComponents(Context context, Glide glide, com.bumptech.glide.Registry registry) {
        OkHttpClient client = SupabaseClient.getOkHttpClient();
        registry.replace(GlideUrl.class, InputStream.class,
                new OkHttpUrlLoader.Factory(client));
    }

    @Override
    public boolean isManifestParsingEnabled() {
        return false;
    }
}