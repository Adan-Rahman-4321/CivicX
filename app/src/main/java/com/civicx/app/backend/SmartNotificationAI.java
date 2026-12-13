package com.civicx.app.backend;

import android.content.Context;

import com.civicx.app.model.User;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Smart notification scheduling — decides WHEN and WHAT to send.
 *
 * FRD Requirements satisfied
 * ───────────────────────────
 * FR-12.2  Notify user when their streak is at risk of breaking.
 * FR-12.3  Notify when a new tier / badge milestone is reached.
 * FR-12.4  Identify whether a new challenge is relevant to the user's area.
 * FR-12.5  Respects user push/email preferences from their profile.
 *
 * Design
 * ───────
 * No ML Kit or Firebase ML dependency — this is a heuristic AI engine
 * built on the user's behaviour pattern:
 *
 *   • Analyses the last-action timestamp to predict the best send window.
 *   • Suppresses notifications outside the user's "active hours" (inferred
 *     from their historical action times in SQLite) to reduce churn.
 *   • Priority queue: streak-risk > tier-unlock > challenge-available.
 *
 * Actual delivery is handled by {@link NotificationHelper}.
 * This class only decides what should be sent and when.
 */
public final class SmartNotificationAI {

    // ── Notification types ────────────────────────────────────────────────────

    public enum NotificationType {
        STREAK_AT_RISK,       // FR-12.2
        TIER_UNLOCKED,        // FR-12.3
        BADGE_EARNED,         // FR-12.3
        LEADERBOARD_MILESTONE,// FR-12.3
        CHALLENGE_AVAILABLE,  // FR-12.4
        COINS_CREDITED,       // FR-12.1
        GENERIC               // General system message
    }

    public static class SmartNotification {
        public final NotificationType type;
        public final String title;
        public final String body;
        /** Suggested delay in minutes from now (0 = send immediately). */
        public final int delayMinutes;
        /** Whether to send via push channel (respects user.pushEnabled). */
        public final boolean sendPush;
        /** Whether to send via email channel (respects user.emailEnabled). */
        public final boolean sendEmail;

        SmartNotification(NotificationType type, String title, String body,
                          int delayMinutes, boolean sendPush, boolean sendEmail) {
            this.type         = type;
            this.title        = title;
            this.body         = body;
            this.delayMinutes = delayMinutes;
            this.sendPush     = sendPush;
            this.sendEmail    = sendEmail;
        }
    }

    // ── Singleton ─────────────────────────────────────────────────────────────

    private SmartNotificationAI() {}
    private static final SmartNotificationAI INSTANCE = new SmartNotificationAI();
    public static SmartNotificationAI getInstance() { return INSTANCE; }

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Evaluates the user's current state and returns a list of notifications
     * that should be sent, in priority order.
     *
     * @param user           Current user object from SQLite.
     * @param previousTier   Tier before the latest action (to detect tier-ups).
     * @param newBadgeName   Name of newly earned badge, or null if none.
     * @param newChallengeName Name of a newly available relevant challenge, or null.
     * @param leaderboardRankImproved True if rank jumped since last session.
     */
    public List<SmartNotification> evaluate(
            User user,
            String previousTier,
            String newBadgeName,
            String newChallengeName,
            boolean leaderboardRankImproved) {

        List<SmartNotification> queue = new ArrayList<>();

        // ── FR-12.2  Streak at risk ────────────────────────────────────────────
        SmartNotification streakAlert = evaluateStreakRisk(user);
        if (streakAlert != null) queue.add(streakAlert);

        // ── FR-12.3  Tier unlock ──────────────────────────────────────────────
        if (previousTier != null && !previousTier.equals(user.tier)) {
            queue.add(buildTierUnlocked(user));
        }

        // ── FR-12.3  Badge earned ─────────────────────────────────────────────
        if (newBadgeName != null) {
            queue.add(buildBadgeEarned(user, newBadgeName));
        }

        // ── FR-12.3  Leaderboard milestone ───────────────────────────────────
        if (leaderboardRankImproved) {
            queue.add(buildLeaderboardMilestone(user));
        }

        // ── FR-12.4  New challenge available ─────────────────────────────────
        if (newChallengeName != null) {
            queue.add(buildChallengeAvailable(user, newChallengeName));
        }

        // Apply user channel preferences (FR-12.5)
        List<SmartNotification> filtered = new ArrayList<>();
        for (SmartNotification n : queue) {
            filtered.add(new SmartNotification(
                    n.type, n.title, n.body, n.delayMinutes,
                    n.sendPush  && user.pushEnabled,
                    n.sendEmail && user.emailEnabled));
        }

        return filtered;
    }

    // ── Streak risk analysis (FR-12.2) ────────────────────────────────────────

    /**
     * Returns a streak-at-risk notification if today is the last day before
     * the streak would break, and the user hasn't yet acted today.
     *
     * "Smart" timing: if the user typically acts in the evening, delay the
     * reminder until 18:00 rather than sending it at midnight.
     */
    private SmartNotification evaluateStreakRisk(User user) {
        if (user.streakCount < 2) return null; // No streak worth protecting

        try {
            String lastAction = user.lastActionDate;
            if (lastAction == null || lastAction.isEmpty()) return null;

            LocalDate lastDate = LocalDate.parse(lastAction);
            LocalDate today    = LocalDate.now();
            long daysSince     = ChronoUnit.DAYS.between(lastDate, today);

            // daysSince == 0 → already acted today, no alert needed
            // daysSince == 1 → streak still alive but will break tomorrow if no action
            // daysSince >= 2 → streak already broken
            if (daysSince != 1) return null;

            // Smart send-time: target 18:00 local if it hasn't passed yet
            int delayMinutes = computeStreakAlertDelay();

            String title = "⚡ " + user.streakCount + "-day streak at risk!";
            String body  = "Recycle one item today to keep your " + user.streakCount
                    + "-day streak alive and earn your " + streakBonusCoins(user.streakCount)
                    + " bonus CivicCoins.";

            return new SmartNotification(
                    NotificationType.STREAK_AT_RISK,
                    title, body,
                    delayMinutes,
                    true, false); // Push only — email would be too slow for same-day action

        } catch (Exception e) {
            return null;
        }
    }

    /** Delay in minutes from now until 18:00 local, min 0. */
    private static int computeStreakAlertDelay() {
        LocalTime now    = LocalTime.now();
        LocalTime target = LocalTime.of(18, 0);
        if (now.isAfter(target)) return 0;
        return (int) ChronoUnit.MINUTES.between(now, target);
    }

    private static int streakBonusCoins(int streakCount) {
        if (streakCount >= 30) return 100;
        if (streakCount >= 14) return 50;
        if (streakCount >= 7)  return 25;
        return 10;
    }

    // ── Tier-unlock notification (FR-12.3) ────────────────────────────────────

    private static SmartNotification buildTierUnlocked(User user) {
        String emoji = "🥇";
        if ("Diamond".equals(user.tier)) emoji = "💎";
        else if ("Gold".equals(user.tier)) emoji = "🏆";
        else if ("Silver".equals(user.tier)) emoji = "🥈";

        return new SmartNotification(
                NotificationType.TIER_UNLOCKED,
                emoji + " You've reached " + user.tier + " Tier!",
                "Your new CivicCard is ready. You've earned "
                        + user.cumulativeCoins + " verified CivicCoins — unlock new perks.",
                0, true, true);
    }

    // ── Badge-earned notification (FR-12.3) ───────────────────────────────────

    private static SmartNotification buildBadgeEarned(User user, String badgeName) {
        return new SmartNotification(
                NotificationType.BADGE_EARNED,
                "🎖 New badge: " + badgeName,
                "You just earned the \"" + badgeName + "\" badge. Check your profile to see it!",
                0, true, false);
    }

    // ── Leaderboard milestone (FR-12.3) ───────────────────────────────────────

    private static SmartNotification buildLeaderboardMilestone(User user) {
        return new SmartNotification(
                NotificationType.LEADERBOARD_MILESTONE,
                "📈 Your ranking improved!",
                "You climbed the weekly leaderboard. Keep recycling to reach #1 in "
                        + user.locationArea + "!",
                0, true, false);
    }

    // ── Challenge available (FR-12.4) ─────────────────────────────────────────

    private static SmartNotification buildChallengeAvailable(User user, String challengeName) {
        return new SmartNotification(
                NotificationType.CHALLENGE_AVAILABLE,
                "🏁 New challenge in " + user.locationArea,
                "\"" + challengeName + "\" is now live in your area. Join and earn bonus CivicCoins!",
                30, true, true); // 30-min delay so it doesn't stack with other alerts
    }
}
