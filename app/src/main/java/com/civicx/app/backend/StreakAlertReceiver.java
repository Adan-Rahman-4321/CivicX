package com.civicx.app.backend;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.civicx.app.model.User;

/**
 * BroadcastReceiver that fires when the AlarmManager triggers a streak-risk alert.
 *
 * FR-12.2 — Notifies the user when their recycling streak is about to break.
 * Scheduled by {@link NotificationHelper#scheduleStreakAlert} at the smart
 * send-time computed by {@link SmartNotificationAI}.
 *
 * Must be declared in AndroidManifest.xml:
 *   <receiver android:name=".backend.StreakAlertReceiver" android:exported="false"/>
 */
public class StreakAlertReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;

        boolean pushEnabled = intent.getBooleanExtra("push_enabled", true);
        if (!pushEnabled) return;

        // Build a minimal User stub — only the fields NotificationHelper needs
        User stub = new User();
        stub.fullName    = intent.getStringExtra("user_name");
        stub.streakCount = intent.getIntExtra("streak", 1);
        stub.pushEnabled = true;

        NotificationHelper.notifyStreakAtRisk(context, stub);
    }
}
