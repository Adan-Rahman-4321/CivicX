package com.civicx.app.backend;

import com.civicx.app.model.VerificationOutcome;

/**
 * Pure-Java verification & anti-fraud scoring rules engine (FR-4.1 to FR-4.8, FR-8.4, FR-8.5).
 */
public final class VerificationRewardEngine {

    public static class RuleInput {
        public String accountStatus;
        public boolean binFoundAndActive;
        public double distanceMeters;
        public double allowedRadiusMeters;
        public long secondsSinceLastBinSubmission; // Long.MAX_VALUE if never
        public int cooldownMinutes;
        public int actionsUsedToday;
        public int dailyCap;
        public int actionsInLastHour;
        public boolean locationSpoofSuspected;
    }

    public static class RuleEvaluation {
        public VerificationOutcome.Status status;
        public int fraudScore;
        public String flagReason;
        public long cooldownRemainingMinutes;
        public String message;
    }

    private VerificationRewardEngine() {
    }

    public static RuleEvaluation evaluateRules(RuleInput in) {
        RuleEvaluation out = new RuleEvaluation();

        if (!"ACTIVE".equalsIgnoreCase(in.accountStatus)) {
            out.status = VerificationOutcome.Status.REJECTED_ACCOUNT_BLOCKED;
            out.fraudScore = 100;
            out.flagReason = "Account " + in.accountStatus;
            out.message = "Your account is currently " + in.accountStatus.toLowerCase(java.util.Locale.US)
                    + " and cannot earn CivicCoins.";
            return out;
        }

        if (!in.binFoundAndActive) {
            out.status = VerificationOutcome.Status.REJECTED_INVALID_BIN;
            out.fraudScore = 20;
            out.flagReason = "Unknown or inactive CivicBin";
            out.message = "Scanned CivicBin QR/NFC tag is inactive or unrecognized.";
            return out;
        }

        int fraudScore = 0;
        StringBuilder reasons = new StringBuilder();

        if (in.locationSpoofSuspected) {
            fraudScore += 60;
            appendReason(reasons, "Location spoofing indicator");
        }

        if (in.actionsInLastHour >= 5) {
            fraudScore += 45;
            appendReason(reasons, "Abnormal frequency (" + in.actionsInLastHour + "/hr)");
        }

        long cooldownSeconds = in.cooldownMinutes * 60L;
        if (in.secondsSinceLastBinSubmission < cooldownSeconds) {
            if (in.secondsSinceLastBinSubmission < 300) {
                // Rapid repeat (<5m) triggers anti-fraud flag for moderator review (FR-4.8)
                fraudScore += 65;
                appendReason(reasons, "Rapid Repeat (" + Math.max(1, in.secondsSinceLastBinSubmission / 60) + "m)");
            } else {
                out.status = VerificationOutcome.Status.REJECTED_COOLDOWN;
                out.cooldownRemainingMinutes = Math.max(1,
                        (cooldownSeconds - in.secondsSinceLastBinSubmission + 59) / 60);
                out.fraudScore = fraudScore;
                out.flagReason = "Cooldown active";
                out.message = "Repeat deposits at the same bin require a " + in.cooldownMinutes
                        + "-minute cooldown (" + out.cooldownRemainingMinutes + "m remaining).";
                return out;
            }
        }

        if (in.distanceMeters > in.allowedRadiusMeters) {
            if (in.distanceMeters > in.allowedRadiusMeters * 5.0) {
                // Large GPS drift (>75m) gets flagged to admin review per FR-4.8
                fraudScore += 70;
                appendReason(reasons, "GPS Drift " + Math.round(in.distanceMeters) + "m");
            } else {
                out.status = VerificationOutcome.Status.REJECTED_PROXIMITY;
                out.fraudScore = fraudScore;
                out.flagReason = "Outside proximity radius";
                out.message = "You are " + Math.round(in.distanceMeters) + " m from this bin. Move within "
                        + Math.round(in.allowedRadiusMeters) + " m to verify your deposit.";
                return out;
            }
        }

        if (fraudScore >= 50) {
            out.status = VerificationOutcome.Status.FLAGGED_FOR_REVIEW;
            out.fraudScore = Math.min(100, fraudScore);
            out.flagReason = reasons.toString();
            out.message = "Suspicious verification pattern detected (" + out.flagReason
                    + "). Routed to Admin Panel for moderator review.";
            return out;
        }

        if (in.actionsUsedToday >= in.dailyCap) {
            out.status = VerificationOutcome.Status.REJECTED_DAILY_CAP;
            out.fraudScore = fraudScore;
            out.flagReason = "Daily reward cap reached";
            out.message = "Daily reward cap reached (" + in.actionsUsedToday + " / " + in.dailyCap
                    + "). CivicCoin rewards reset tomorrow at 00:00.";
            return out;
        }

        out.status = VerificationOutcome.Status.APPROVED;
        out.fraudScore = fraudScore;
        out.message = "Verified successfully.";
        return out;
    }

    /**
     * Computes updated streak given previous action date and today's date (yyyy-MM-dd).
     * Resets streak to 1 if gap > 1 day (FR-8.4, FR-8.5).
     */
    public static int computeNextStreak(int currentStreak, String lastActionDate, String todayDate) {
        if (todayDate == null) return Math.max(1, currentStreak);
        if (lastActionDate == null || lastActionDate.isEmpty()) return 1;
        if (lastActionDate.equals(todayDate)) return Math.max(1, currentStreak);
        try {
            java.time.LocalDate last = java.time.LocalDate.parse(lastActionDate);
            java.time.LocalDate today = java.time.LocalDate.parse(todayDate);
            long diff = java.time.temporal.ChronoUnit.DAYS.between(last, today);
            if (diff == 1) {
                return currentStreak + 1;
            }
            return 1; // Broken by inactivity > 1 day (FR-8.5)
        } catch (Exception e) {
            return 1;
        }
    }

    private static void appendReason(StringBuilder sb, String reason) {
        if (sb.length() > 0) sb.append("; ");
        sb.append(reason);
    }
}
