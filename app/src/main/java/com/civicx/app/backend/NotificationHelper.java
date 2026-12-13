package com.civicx.app.backend;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.civicx.app.R;
import com.civicx.app.model.User;

public final class NotificationHelper {

    public static final String CHANNEL_ID = "civicx_rewards";

    private NotificationHelper() {
    }

    public static void createChannels(Context context) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID,
                "CivicX Rewards & Alerts",
                NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("Verification credits, streak alerts, tier unlocks, and challenges");
        nm.createNotificationChannel(ch);
    }

    public static void notifyCoinCredit(Context context, User user, String message) {
        if (user != null && !user.pushEnabled) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_recycling)
                .setContentTitle("CivicX Verification Approved")
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true);
        NotificationManagerCompat.from(context).notify((int) (System.currentTimeMillis() & 0x7FFFFFFF), builder.build());
    }
}
