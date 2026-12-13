package com.civicx.app;

import android.app.Application;

import com.civicx.app.backend.JwtSessionManager;
import com.civicx.app.backend.NotificationHelper;

public class CivicXApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        new JwtSessionManager(this).applySavedTheme();
        NotificationHelper.createChannels(this);
    }
}
