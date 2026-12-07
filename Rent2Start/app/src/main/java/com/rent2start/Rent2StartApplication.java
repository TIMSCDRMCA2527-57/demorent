package com.rent2start;

import android.app.Application;

import com.rent2start.auth.SessionManager;
import com.rent2start.network.SupabaseClient;

public class Rent2StartApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        SupabaseClient.init(this);
        SessionManager.init(this);
    }
}