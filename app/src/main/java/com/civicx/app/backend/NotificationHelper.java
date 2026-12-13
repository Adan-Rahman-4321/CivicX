package com.civicx.app.backend;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.civicx.app.R;
import com.civicx.app.model.User;

public final class NotificationHelper {

    public static final String CHANNEL_ID         = "civicx_rewards";
    public static final String CHANNEL_ID_STREAK  = "civicx_streak";
    public static final String CHANNEL_ID_TIER    = "civicx_tier";

    private NotificationHelper() {}

    // ── Channel setup ─────────────────────────────────────────────────────────

    public static void createChannels(Context context) {
        NotificationManager nm =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        // Coin credits
        NotificationChannel coins = new NotificationChannel(
                CHANNEL_ID, "CivicX Rewards & Alerts",
                NotificationManager.IMPORTANCE_DEFAULT);
        coins.setDescription("Verification credits, streak alerts, tier unlocks, and challenges");
        nm.createNotificationChannel(coins);

        // Streak alerts — higher importance so they break through DND
        NotificationChannel streak = new NotificationChannel(
                CHANNEL_ID_STREAK, "Streak Alerts",
                NotificationManager.IMPORTANCE_HIGH);
        streak.setDescription("Reminders when your recycling streak is about to break");
        nm.createNotificationChannel(streak);

        // Tier unlocks
        NotificationChannel tier = new NotificationChannel(
                CHANNEL_ID_TIER, "Tier & Badge Unlocks",
                NotificationManager.IMPORTANCE_DEFAULT);
        tier.setDescription("Notifications when you reach a new CivicCard tier");
        nm.createNotificationChannel(tier);
    }

    // ── FR-12.1 — Coin credit ─────────────────────────────────────────────────

    public static void notifyCoinCredit(Context context, User user, String message) {
        if (user != null && !user.pushEnabled) return;
        if (!hasNotifPermission(context)) return;
        notify(context, CHANNEL_ID,
                "CivicX Verification Approved ✓",
                message,
                NotificationCompat.PRIORITY_DEFAULT);
    }

    // ── FR-12.3 — Tier upgrade ────────────────────────────────────────────────

    /**
     * Fires immediately when the user crosses a tier threshold.
     * Called by SmartNotificationAI evaluation after a successful verification.
     */
    public static void notifyTierUpgrade(Context context, User user) {
        if (user != null && !user.pushEnabled) return;
        if (!hasNotifPermission(context)) return;
        String emoji = "Diamond".equals(user.tier) ? "💎"
                : "Gold".equals(user.tier) ? "🏆"
                : "🥈";
        notify(context, CHANNEL_ID_TIER,
                emoji + " You've reached " + user.tier + " Tier!",
                "Your new CivicCard is ready. Tap to view your updated profile.",
                NotificationCompat.PRIORITY_DEFAULT);
    }

    // ── FR-12.2 — Streak at risk (SmartNotificationAI delayed alert) ──────────

    /**
     * Schedules a streak-risk push notification to fire after {@code delayMinutes}.
     * Uses AlarmManager so the alert still fires even if the app is in the background.
     *
     * @param delayMinutes Minutes from now to fire (0 = immediate).
     */
    public static void scheduleStreakAlert(Context context, User user, int delayMinutes) {
        if (user == null || !user.pushEnabled) return;
        if (!hasNotifPermission(context)) return;

        // For delay == 0 fire immediately
        if (delayMinutes <= 0) {
            notifyStreakAtRisk(context, user);
            return;
        }

        // Schedule via AlarmManager
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        Intent intent = new Intent(context, StreakAlertReceiver.class);
        intent.putExtra("user_name",   user.fullName);
        intent.putExtra("streak",      user.streakCount);
        intent.putExtra("push_enabled", user.pushEnabled);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pi = PendingIntent.getBroadcast(
                context, (int) user.id, intent, flags);

        long triggerMs = System.currentTimeMillis() + (long) delayMinutes * 60_000L;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi);
        } else {
            am.setExact(AlarmManager.RTC_WAKEUP, triggerMs, pi);
        }
    }

    /** Fires the streak-at-risk notification immediately. */
    public static void notifyStreakAtRisk(Context context, User user) {
        if (user == null || !user.pushEnabled) return;
        if (!hasNotifPermission(context)) return;
        notify(context, CHANNEL_ID_STREAK,
                "⚡ " + user.streakCount + "-day streak at risk!",
                "Recycle something today to keep your streak alive and earn bonus CivicCoins.",
                NotificationCompat.PRIORITY_HIGH);
    }

    // ── Shared helper ─────────────────────────────────────────────────────────

    private static void notify(Context context, String channelId,
                                String title, String text, int priority) {
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_recycling)
                .setContentTitle(title)
                .setContentText(text)
                .setPriority(priority)
                .setAutoCancel(true);
        NotificationManagerCompat.from(context)
                .notify((int) (System.currentTimeMillis() & 0x7FFFFFFF), builder.build());
    }

    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    private static boolean hasNotifPermission(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ActivityCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }
}
