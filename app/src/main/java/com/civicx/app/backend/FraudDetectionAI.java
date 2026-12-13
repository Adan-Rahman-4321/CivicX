package com.civicx.app.backend;

import android.location.Location;
import android.os.Build;
import android.util.Log;

import java.util.List;

/**
 * AI-enhanced fraud detection for the Verification & Reward Engine.
 *
 * FRD Requirements satisfied
 * ───────────────────────────
 * FR-4.8  Score suspicious verification patterns:
 *           • Abnormal submission frequency
 *           • Location spoofing indicators (mock provider, impossible speed,
 *             altitude anomaly, accuracy too perfect)
 *           • Device emulator fingerprint
 *           • Rapid-fire multi-bin attempts
 *         Route flagged events to admin review instead of auto-approving.
 * FR-4.4  Reject / flag attempts that fail location or timestamp checks.
 *
 * Design
 * ───────
 * This class is a pure-Java scoring engine — no ML Kit dependency.
 * It analyses the signals available on-device (GPS metadata, timing,
 * frequency history) to compute a 0–100 fraud score.
 *
 *   0–29   → CLEAN      (auto-approve)
 *  30–59   → SUSPICIOUS (approve with note, monitor)
 *  60–79   → FLAG       (route to Admin review queue, FR-10.5)
 *  80–100  → REJECT     (hard block, log for audit FR-10.8)
 *
 * The existing {@link VerificationRewardEngine} handles the
 * proximity-radius and cooldown rules; this class handles the deeper
 * behavioural signals.
 */
public final class FraudDetectionAI {

    private static final String TAG = "FraudDetectionAI";

    // ── Score thresholds ──────────────────────────────────────────────────────
    public static final int THRESHOLD_CLEAN      = 30;
    public static final int THRESHOLD_SUSPICIOUS = 60;
    public static final int THRESHOLD_REJECT     = 80;

    // ── Signal weights ────────────────────────────────────────────────────────
    private static final int W_MOCK_PROVIDER      = 70; // GPS mock provider active
    private static final int W_EMULATOR           = 40; // Running on emulator
    private static final int W_IMPOSSIBLE_SPEED   = 65; // Speed implies teleportation
    private static final int W_PERFECT_ACCURACY   = 25; // Suspiciously precise GPS (<1m)
    private static final int W_ALTITUDE_ANOMALY   = 20; // Altitude stuck at 0 / round number
    private static final int W_HIGH_FREQUENCY     = 45; // ≥5 events per hour
    private static final int W_VERY_HIGH_FREQ     = 65; // ≥10 events per hour
    private static final int W_RAPID_BIN_SWEEP    = 50; // Multiple different bins in <15m
    private static final int W_NIGHT_BURST        = 15; // Activity between 01:00–04:00
    private static final int W_ZERO_STREAK_COINS  = 20; // Large coins with zero prior activity

    // ── Result ────────────────────────────────────────────────────────────────

    public enum Decision { CLEAN, SUSPICIOUS, FLAG, REJECT }

    public static class FraudResult {
        public final int      score;
        public final Decision decision;
        public final String   reason;
        public final boolean  shouldBlockReward;

        FraudResult(int score, Decision decision, String reason) {
            this.score            = score;
            this.decision         = decision;
            this.reason           = reason;
            this.shouldBlockReward = decision == Decision.REJECT || decision == Decision.FLAG;
        }
    }

    // ── Input model ───────────────────────────────────────────────────────────

    public static class FraudInput {
        // Location signals
        /** Android Location object from GPS/Network provider. May be null. */
        public Location currentLocation;
        /** Location from the previous verification event. May be null. */
        public Location previousLocation;
        /** Milliseconds elapsed since previous event (Long.MAX_VALUE if first). */
        public long msSincePreviousEvent;

        // Frequency signals
        /** Number of verification events submitted in the last 60 minutes. */
        public int eventsLastHour;
        /** Number of distinct bin IDs scanned in the last 15 minutes. */
        public int distinctBinsLast15Min;
        /** User's total verified actions since account creation. */
        public int lifetimeVerifiedActions;
        /** CivicCoins this session is about to award. */
        public int pendingCoinAward;

        // Temporal signals
        /** Local hour of day 0–23 when event was submitted. */
        public int localHourOfDay;

        // Device signals (populated once per session)
        public boolean isEmulator;
    }

    // ── Singleton ─────────────────────────────────────────────────────────────

    private FraudDetectionAI() {}

    private static final FraudDetectionAI INSTANCE = new FraudDetectionAI();
    public static FraudDetectionAI getInstance() { return INSTANCE; }

    // ── Main scoring method ───────────────────────────────────────────────────

    /**
     * Analyses all available signals and returns a fraud decision.
     * This is called synchronously before the VerificationRewardEngine rules.
     */
    public FraudResult evaluate(FraudInput input) {
        int score = 0;
        StringBuilder reasons = new StringBuilder();

        // ── 1. Emulator detection ─────────────────────────────────────────────
        if (input.isEmulator || isEmulatorDevice()) {
            score += W_EMULATOR;
            append(reasons, "Emulator device");
        }

        // ── 2. GPS / Location signals ─────────────────────────────────────────
        if (input.currentLocation != null) {
            Location loc = input.currentLocation;

            // Mock provider check (FR-4.8 — location spoofing)
            if (isMockLocation(loc)) {
                score += W_MOCK_PROVIDER;
                append(reasons, "Mock GPS provider");
            }

            // Suspiciously perfect accuracy (<1 m) — real GPS is never this precise
            if (loc.hasAccuracy() && loc.getAccuracy() < 1.0f) {
                score += W_PERFECT_ACCURACY;
                append(reasons, "GPS accuracy too perfect (" + loc.getAccuracy() + "m)");
            }

            // Altitude stuck at exactly 0 or a round number while altitude is claimed
            if (loc.hasAltitude()) {
                double alt = loc.getAltitude();
                if (alt == 0.0 || (alt % 100 == 0 && Math.abs(alt) > 0)) {
                    score += W_ALTITUDE_ANOMALY;
                    append(reasons, "Anomalous altitude (" + alt + "m)");
                }
            }

            // Impossible travel speed between events
            if (input.previousLocation != null && input.msSincePreviousEvent > 0
                    && input.msSincePreviousEvent < Long.MAX_VALUE) {
                float distMeters  = input.currentLocation.distanceTo(input.previousLocation);
                float elapsedSecs = input.msSincePreviousEvent / 1000f;
                float speedMps    = distMeters / elapsedSecs;
                // > 50 m/s (~180 km/h) is impossible for a pedestrian civic action
                if (speedMps > 50f) {
                    score += W_IMPOSSIBLE_SPEED;
                    append(reasons, "Impossible speed "
                            + String.format(java.util.Locale.US, "%.0f", speedMps) + " m/s");
                }
            }
        }

        // ── 3. Frequency signals ──────────────────────────────────────────────
        if (input.eventsLastHour >= 10) {
            score += W_VERY_HIGH_FREQ;
            append(reasons, "Very high frequency (" + input.eventsLastHour + "/hr)");
        } else if (input.eventsLastHour >= 5) {
            score += W_HIGH_FREQUENCY;
            append(reasons, "High frequency (" + input.eventsLastHour + "/hr)");
        }

        // Multiple different bins in a very short window (bin-sweeping pattern)
        if (input.distinctBinsLast15Min >= 4) {
            score += W_RAPID_BIN_SWEEP;
            append(reasons, "Rapid bin-sweep (" + input.distinctBinsLast15Min + " bins/15min)");
        }

        // ── 4. Temporal signal ────────────────────────────────────────────────
        if (input.localHourOfDay >= 1 && input.localHourOfDay <= 4) {
            score += W_NIGHT_BURST;
            append(reasons, "Night-time burst (hour=" + input.localHourOfDay + ")");
        }

        // ── 5. Account-history signal ─────────────────────────────────────────
        // New account (<5 lifetime actions) attempting to earn large coin award
        if (input.lifetimeVerifiedActions < 5 && input.pendingCoinAward > 50) {
            score += W_ZERO_STREAK_COINS;
            append(reasons, "New account, large award pending");
        }

        score = Math.min(100, score);
        String reasonStr = reasons.length() > 0 ? reasons.toString() : "No anomalies detected";
        Decision decision = scoreToDecision(score);

        Log.d(TAG, "Fraud score=" + score + " decision=" + decision + " — " + reasonStr);
        return new FraudResult(score, decision, reasonStr);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static Decision scoreToDecision(int score) {
        if (score >= THRESHOLD_REJECT)     return Decision.REJECT;
        if (score >= THRESHOLD_SUSPICIOUS) return Decision.FLAG;
        if (score >= THRESHOLD_CLEAN)      return Decision.SUSPICIOUS;
        return Decision.CLEAN;
    }

    /**
     * Detects Android mock location providers.
     * On API 31+ uses {@code isMock()}; on older APIs uses the deprecated
     * {@code isFromMockProvider()}.
     */
    @SuppressWarnings("deprecation")
    private static boolean isMockLocation(Location loc) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return loc.isMock();
        } else {
            return loc.isFromMockProvider();
        }
    }

    /**
     * Checks common emulator device fingerprints.
     * Not foolproof but catches stock Android emulators used for farming.
     */
    private static boolean isEmulatorDevice() {
        String model = android.os.Build.MODEL.toLowerCase(java.util.Locale.US);
        String product = android.os.Build.PRODUCT.toLowerCase(java.util.Locale.US);
        String hardware = android.os.Build.HARDWARE.toLowerCase(java.util.Locale.US);
        return model.contains("sdk")
                || model.contains("emulator")
                || model.contains("android sdk built for x86")
                || product.contains("sdk")
                || product.contains("gphone")
                || product.contains("emulator")
                || hardware.contains("goldfish")
                || hardware.contains("ranchu");
    }

    private static void append(StringBuilder sb, String msg) {
        if (sb.length() > 0) sb.append("; ");
        sb.append(msg);
    }
}
