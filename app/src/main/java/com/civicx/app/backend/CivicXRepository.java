package com.civicx.app.backend;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.civicx.app.model.AppNotification;
import com.civicx.app.model.AuditLogEntry;
import com.civicx.app.model.Challenge;
import com.civicx.app.model.CivicBin;
import com.civicx.app.model.CleanupEvent;
import com.civicx.app.model.CommunityCause;
import com.civicx.app.model.DumpingReport;
import com.civicx.app.model.LeaderboardEntry;
import com.civicx.app.model.RedemptionVoucher;
import com.civicx.app.model.RewardItem;
import com.civicx.app.model.TrashScan;
import com.civicx.app.model.User;
import com.civicx.app.model.VerificationEvent;
import com.civicx.app.model.VerificationOutcome;
import com.civicx.app.model.WalletTransaction;
import com.civicx.app.model.WasteCategory;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
/**
 * Single source of truth repository over SQLite for all CivicX modules.
 */
public class CivicXRepository {

    public static final double DEFAULT_USER_LAT = 37.77492;
    public static final double DEFAULT_USER_LNG = -122.41939;

    private final CivicXDatabaseHelper dbHelper;
    private final JwtSessionManager sessionManager;
    private final Context appContext;
    private final Random random = new Random();

    public CivicXRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.dbHelper = CivicXDatabaseHelper.getInstance(appContext);
        this.sessionManager = new JwtSessionManager(appContext);
    }

    public JwtSessionManager getSessionManager() {
        return sessionManager;
    }

    // ==================== AUTH & PROFILE (FR-1.1 to FR-1.8) ====================

    public User signIn(String emailOrPhone, String password) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String hash = JwtSessionManager.hashPassword(password);
        try (Cursor c = db.rawQuery(
                "SELECT * FROM users WHERE LOWER(email_or_phone) = LOWER(?) AND password_hash = ?",
                new String[]{emailOrPhone.trim(), hash})) {
            if (c.moveToFirst()) {
                User user = readUser(c);
                if ("BANNED".equalsIgnoreCase(user.status)) {
                    return null;
                }
                sessionManager.saveSession(user.id, user.civicId, user.role);
                return user;
            }
        }
        return null;
    }

    public User signInDemoByRole(String role) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT * FROM users WHERE role = ? ORDER BY id ASC LIMIT 1",
                new String[]{role})) {
            if (c.moveToFirst()) {
                User user = readUser(c);
                sessionManager.saveSession(user.id, user.civicId, user.role);
                return user;
            }
        }
        return null;
    }

    public User registerUser(String fullName, String emailOrPhone, String area, String password, String provider) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        // Check duplicate
        try (Cursor c = db.rawQuery(
                "SELECT * FROM users WHERE LOWER(email_or_phone) = LOWER(?)",
                new String[]{emailOrPhone.trim()})) {
            if (c.moveToFirst()) {
                if (!"EMAIL".equals(provider)) {
                    User existing = readUser(c);
                    sessionManager.saveSession(existing.id, existing.civicId, existing.role);
                    return existing;
                }
                return null;
            }
        }
        String civicId = generateUniqueCivicId(db);
        long now = System.currentTimeMillis();
        ContentValues cv = new ContentValues();
        cv.put("civic_id", civicId);
        cv.put("full_name", fullName.trim());
        cv.put("email_or_phone", emailOrPhone.trim());
        cv.put("password_hash", JwtSessionManager.hashPassword(password));
        cv.put("auth_provider", provider);
        cv.put("role", "CITIZEN");
        cv.put("location_area", area == null || area.trim().isEmpty() ? "Oak Park District" : area.trim());
        cv.put("university", "Metro State University");
        cv.put("workplace", "Community Member");
        cv.put("contact_info", emailOrPhone.trim());
        cv.put("civic_score", 50);
        cv.put("cumulative_coins", 50);
        cv.put("wallet_balance", 50);
        cv.put("streak_count", 1);
        cv.put("last_action_date", todayIso());
        cv.put("verified_actions_count", 0);
        cv.put("tier", "Bronze");
        cv.put("status", "ACTIVE");
        cv.put("push_enabled", 1);
        cv.put("email_enabled", 1);
        cv.put("created_at", now);
        long id = db.insert("users", null, cv);
        if (id > 0) {
            insertTransactionInternal(db, id, "CREDIT", 50, "Welcome CivicX Bonus", "CivicID Issued: " + civicId, now);
            insertNotificationInternal(db, id, "SYSTEM", "Welcome to CivicX! Your CivicID is " + civicId + ".", now);
            sessionManager.saveSession(id, civicId, "CITIZEN");
            return getUserById(id);
        }
        return null;
    }

    public boolean resetPassword(String emailOrPhone, String newPassword) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("password_hash", JwtSessionManager.hashPassword(newPassword));
        int updated = db.update("users", cv, "LOWER(email_or_phone) = LOWER(?)", new String[]{emailOrPhone.trim()});
        return updated > 0;
    }

    /**
     * Returns true if an account with the given email/phone exists.
     * Used by ForgotPasswordActivity to validate the input before proceeding.
     */
    public boolean emailExists(String emailOrPhone) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT 1 FROM users WHERE LOWER(email_or_phone) = LOWER(?) LIMIT 1",
                new String[]{emailOrPhone.trim()});
        boolean exists = c.moveToFirst();
        c.close();
        return exists;
    }

    /**
     * Firebase Authentication Integration.
     *
     * Called after a successful Firebase sign-in/registration.
     * Looks up the local SQLite user by email:
     *   - If found  → starts a local session and returns the User.
     *   - If not found → creates a new local user record (first-time Firebase user)
     *     then starts a session and returns the new User.
     *
     * This keeps Firebase as the authentication authority while SQLite
     * remains the authorization / data store.
     *
     * @param firebaseUid  FirebaseUser.getUid()
     * @param email        FirebaseUser.getEmail()
     * @param displayName  FirebaseUser.getDisplayName() — may be null for email/password accounts
     */
    public User createOrSyncFirebaseUser(String firebaseUid, String email, String displayName) {
        if (email == null || email.trim().isEmpty()) return null;

        SQLiteDatabase db = dbHelper.getWritableDatabase();

        // 1. Try to find existing user by email
        try (Cursor c = db.rawQuery(
                "SELECT * FROM users WHERE LOWER(email_or_phone) = LOWER(?)",
                new String[]{email.trim()})) {
            if (c.moveToFirst()) {
                User existing = readUser(c);
                // Store the Firebase UID in the local record if not already set
                db.execSQL(
                        "UPDATE users SET firebase_uid = ? WHERE id = ? AND (firebase_uid IS NULL OR firebase_uid = '')",
                        new Object[]{firebaseUid, existing.id});
                sessionManager.saveSession(existing.id, existing.civicId, existing.role);
                return existing;
            }
        }

        // 2. No local record — create one for this Firebase user
        String name = (displayName != null && !displayName.trim().isEmpty())
                ? displayName.trim() : email.split("@")[0];
        String civicId = generateUniqueCivicId(db);
        long now = System.currentTimeMillis();

        ContentValues cv = new ContentValues();
        cv.put("firebase_uid", firebaseUid);
        cv.put("civic_id", civicId);
        cv.put("full_name", name);
        cv.put("email_or_phone", email.trim());
        cv.put("password_hash", "FIREBASE_AUTH"); // no local password needed
        cv.put("auth_provider", "FIREBASE");
        cv.put("role", "CITIZEN");
        cv.put("location_area", "Oak Park District");
        cv.put("university", "Metro State University");
        cv.put("workplace", "Community Member");
        cv.put("contact_info", email.trim());
        cv.put("civic_score", 50);
        cv.put("cumulative_coins", 50);
        cv.put("wallet_balance", 50);
        cv.put("streak_count", 1);
        cv.put("last_action_date", todayIso());
        cv.put("verified_actions_count", 0);
        cv.put("tier", "Bronze");
        cv.put("status", "ACTIVE");
        cv.put("push_enabled", 1);
        cv.put("email_enabled", 1);
        cv.put("created_at", now);

        long id = db.insert("users", null, cv);
        if (id > 0) {
            insertTransactionInternal(db, id, "CREDIT", 50, "Welcome CivicX Bonus", "CivicID Issued: " + civicId, now);
            insertNotificationInternal(db, id, "SYSTEM",
                    "Welcome to CivicX! Your CivicID is " + civicId + ".", now);
            sessionManager.saveSession(id, civicId, "CITIZEN");
            return getUserById(id);
        }
        return null;
    }

    /** Updates the location area for a user — called after Firebase registration when area is provided. */
    public void updateUserArea(long userId, String area) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("location_area", area.trim());
        db.update("users", cv, "id = ?", new String[]{String.valueOf(userId)});
    }

    public User getCurrentUser() {
        long uid = sessionManager.getCurrentUserId();
        if (uid <= 0) return null;
        return getUserById(uid);
    }

    public User getUserById(long userId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM users WHERE id = ?", new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst()) return readUser(c);
        }
        return null;
    }

    public boolean updateProfile(long userId, String fullName, String area, String contactInfo, String avatarUri) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("full_name", fullName.trim());
        cv.put("location_area", area.trim());
        cv.put("contact_info", contactInfo.trim());
        if (avatarUri != null) {
            cv.put("avatar_uri", avatarUri);
        }
        return db.update("users", cv, "id = ?", new String[]{String.valueOf(userId)}) > 0;
    }

    public void updateNotificationPreferences(long userId, boolean pushEnabled, boolean emailEnabled) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("push_enabled", pushEnabled ? 1 : 0);
        cv.put("email_enabled", emailEnabled ? 1 : 0);
        db.update("users", cv, "id = ?", new String[]{String.valueOf(userId)});
    }

    public int getUserRank(long userId, String areaFilter) {
        List<LeaderboardEntry> list = getLeaderboard("ALL_TIME", areaFilter == null ? "CITY" : "NEIGHBORHOOD", "ALL", userId);
        for (LeaderboardEntry entry : list) {
            if (entry.userId == userId) return entry.rank;
        }
        return list.size() + 1;
    }

    // ==================== TRASH SCANNER (FR-2.1 to FR-2.6) ====================

    public List<WasteCategory> getWasteCategories() {
        List<WasteCategory> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM waste_categories_config", null)) {
            while (c.moveToNext()) {
                WasteCategory wc = new WasteCategory();
                wc.categoryKey = c.getString(c.getColumnIndexOrThrow("category_key"));
                wc.displayName = c.getString(c.getColumnIndexOrThrow("display_name"));
                wc.binGuidance = c.getString(c.getColumnIndexOrThrow("bin_guidance"));
                wc.coinValue = c.getInt(c.getColumnIndexOrThrow("coin_value"));
                wc.minCoinValue = c.getInt(c.getColumnIndexOrThrow("min_coin_value"));
                wc.maxCoinValue = c.getInt(c.getColumnIndexOrThrow("max_coin_value"));
                list.add(wc);
            }
        }
        return list;
    }

    public long logTrashScan(long userId, String photoUri, String categoryKey, int estimatedCoins, String guidance) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("user_id", userId);
        cv.put("photo_uri", photoUri);
        cv.put("category_key", categoryKey);
        cv.put("estimated_coins", estimatedCoins);
        cv.put("guidance", guidance);
        cv.put("status", "PENDING_VERIFY");
        cv.put("created_at", System.currentTimeMillis());
        return db.insert("trash_scans", null, cv);
    }

    public TrashScan getScanById(long scanId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM trash_scans WHERE id = ?", new String[]{String.valueOf(scanId)})) {
            if (c.moveToFirst()) {
                TrashScan scan = new TrashScan();
                scan.id = c.getLong(c.getColumnIndexOrThrow("id"));
                scan.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
                scan.photoUri = c.getString(c.getColumnIndexOrThrow("photo_uri"));
                scan.categoryKey = c.getString(c.getColumnIndexOrThrow("category_key"));
                scan.estimatedCoins = c.getInt(c.getColumnIndexOrThrow("estimated_coins"));
                scan.guidance = c.getString(c.getColumnIndexOrThrow("guidance"));
                scan.status = c.getString(c.getColumnIndexOrThrow("status"));
                scan.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
                return scan;
            }
        }
        return null;
    }

    // ==================== CIVIC MAP & DUMPING REPORTS (FR-3.1 to FR-3.6) ====================

    public List<CivicBin> getActiveBins() {
        return getBins(true);
    }

    public List<CivicBin> getBins(boolean activeOnly) {
        List<CivicBin> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = activeOnly ? "SELECT * FROM civic_bins WHERE is_active = 1 ORDER BY id ASC"
                : "SELECT * FROM civic_bins ORDER BY id ASC";
        try (Cursor c = db.rawQuery(sql, null)) {
            while (c.moveToNext()) {
                list.add(readBin(c));
            }
        }
        return list;
    }

    public CivicBin getBinByCodeOrNfc(String codeOrTag) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT * FROM civic_bins WHERE UPPER(bin_code) = UPPER(?) OR UPPER(nfc_tag_id) = UPPER(?)",
                new String[]{codeOrTag.trim(), codeOrTag.trim()})) {
            if (c.moveToFirst()) return readBin(c);
        }
        return null;
    }

    public List<CleanupEvent> getCleanupEvents() {
        List<CleanupEvent> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM cleanup_events ORDER BY id ASC", null)) {
            while (c.moveToNext()) {
                CleanupEvent e = new CleanupEvent();
                e.id = c.getLong(c.getColumnIndexOrThrow("id"));
                e.eventCode = c.getString(c.getColumnIndexOrThrow("event_code"));
                e.title = c.getString(c.getColumnIndexOrThrow("title"));
                e.hostName = c.getString(c.getColumnIndexOrThrow("host_name"));
                e.scheduleLabel = c.getString(c.getColumnIndexOrThrow("schedule_label"));
                e.locationName = c.getString(c.getColumnIndexOrThrow("location_name"));
                e.latitude = c.getDouble(c.getColumnIndexOrThrow("latitude"));
                e.longitude = c.getDouble(c.getColumnIndexOrThrow("longitude"));
                e.rewardCoins = c.getInt(c.getColumnIndexOrThrow("reward_coins"));
                list.add(e);
            }
        }
        return list;
    }

    public List<DumpingReport> getDumpingReports() {
        List<DumpingReport> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT dr.*, u.civic_id, u.full_name FROM dumping_reports dr " +
                        "JOIN users u ON dr.reporter_user_id = u.id ORDER BY dr.created_at DESC", null)) {
            while (c.moveToNext()) {
                DumpingReport r = new DumpingReport();
                r.id = c.getLong(c.getColumnIndexOrThrow("id"));
                r.reportCode = c.getString(c.getColumnIndexOrThrow("report_code"));
                r.reporterUserId = c.getLong(c.getColumnIndexOrThrow("reporter_user_id"));
                r.reporterCivicId = c.getString(c.getColumnIndexOrThrow("civic_id"));
                r.reporterName = c.getString(c.getColumnIndexOrThrow("full_name"));
                r.locationLabel = c.getString(c.getColumnIndexOrThrow("location_label"));
                r.latitude = c.getDouble(c.getColumnIndexOrThrow("latitude"));
                r.longitude = c.getDouble(c.getColumnIndexOrThrow("longitude"));
                r.photoUri = c.getString(c.getColumnIndexOrThrow("photo_uri"));
                r.description = c.getString(c.getColumnIndexOrThrow("description"));
                r.status = c.getString(c.getColumnIndexOrThrow("status"));
                r.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
                list.add(r);
            }
        }
        return list;
    }

    public String submitDumpingReport(long userId, String locationLabel, double lat, double lng,
                                      String photoUri, String description) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String code = "#" + (883 + random.nextInt(900));
        ContentValues cv = new ContentValues();
        cv.put("report_code", code);
        cv.put("reporter_user_id", userId);
        cv.put("location_label", locationLabel);
        cv.put("latitude", lat);
        cv.put("longitude", lng);
        cv.put("photo_uri", photoUri);
        cv.put("description", description);
        cv.put("status", "PENDING");
        cv.put("created_at", System.currentTimeMillis());
        db.insert("dumping_reports", null, cv);
        return code;
    }

    // ==================== VERIFICATION & REWARD ENGINE (FR-4.1 to FR-4.8) ====================

    public int getConfigInt(String key, int defaultVal) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT config_value FROM system_config WHERE config_key = ?", new String[]{key})) {
            if (c.moveToFirst()) return Integer.parseInt(c.getString(0));
        } catch (Exception ignored) {
        }
        return defaultVal;
    }

    public int getActionsUsedToday(long userId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        long startOfDay = getStartOfTodayMs();
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM verification_events WHERE user_id = ? AND status = 'APPROVED' AND created_at >= ?",
                new String[]{String.valueOf(userId), String.valueOf(startOfDay)})) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 0;
    }

    /** FR-4.8 — Number of verification events submitted in the last 60 minutes. */
    public int getActionsInLastHour(long userId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        long oneHourAgo = System.currentTimeMillis() - 3_600_000L;
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM verification_events WHERE user_id = ? AND created_at >= ?",
                new String[]{String.valueOf(userId), String.valueOf(oneHourAgo)})) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 0;
    }

    /** FR-4.8 — Number of distinct bins scanned in the last 15 minutes (bin-sweep detection). */
    public int getDistinctBinsLast15Min(long userId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        long fifteenMinAgo = System.currentTimeMillis() - 900_000L;
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(DISTINCT bin_id) FROM verification_events WHERE user_id = ? AND created_at >= ?",
                new String[]{String.valueOf(userId), String.valueOf(fifteenMinAgo)})) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 0;
    }

    public long getSecondsSinceLastBinSubmission(long userId, long binId) {
        try (Cursor c = db.rawQuery(
                "SELECT MAX(created_at) FROM verification_events WHERE user_id = ? AND bin_id = ? AND status IN ('APPROVED', 'FLAGGED')",
                new String[]{String.valueOf(userId), String.valueOf(binId)})) {
            if (c.moveToFirst() && !c.isNull(0)) {
                long lastTs = c.getLong(0);
                return Math.max(0L, (System.currentTimeMillis() - lastTs) / 1000L);
            }
        }
        return Long.MAX_VALUE;
    }

    public VerificationOutcome verifyBinDeposit(long userId, long scanId, String binCodeOrTag, String categoryKey,
                                                String eventType, double userLat, double userLng,
                                                boolean spoofSimulated) {
        User user = getUserById(userId);
        CivicBin bin = getBinByCodeOrNfc(binCodeOrTag);
        int radius = getConfigInt("proximity_radius_m", 15);
        int cooldownMin = getConfigInt("cooldown_minutes", 15);
        int dailyCap = getConfigInt("daily_action_cap", 10);
        int actionsToday = getActionsUsedToday(userId);

        VerificationRewardEngine.RuleInput input = new VerificationRewardEngine.RuleInput();
        input.accountStatus = user != null ? user.status : "SUSPENDED";
        input.binFoundAndActive = bin != null && bin.isActive;
        input.allowedRadiusMeters = radius;
        input.cooldownMinutes = cooldownMin;
        input.dailyCap = dailyCap;
        input.actionsUsedToday = actionsToday;
        input.locationSpoofSuspected = spoofSimulated;

        if (bin != null) {
            input.distanceMeters = GeoUtils.haversineMeters(userLat, userLng, bin.latitude, bin.longitude);
            input.secondsSinceLastBinSubmission = getSecondsSinceLastBinSubmission(userId, bin.id);
        } else {
            input.distanceMeters = 9999;
            input.secondsSinceLastBinSubmission = Long.MAX_VALUE;
        }
        input.actionsInLastHour = countActionsLastHour(userId);

        VerificationRewardEngine.RuleEvaluation eval = VerificationRewardEngine.evaluateRules(input);
        int coinValue = getCategoryCoinValue(categoryKey);
        String eventCode = "EV-" + (10000 + random.nextInt(89999));

        VerificationOutcome outcome = new VerificationOutcome();
        outcome.status = eval.status;
        outcome.eventCode = eventCode;
        outcome.distanceMeters = input.distanceMeters;
        outcome.cooldownRemainingMinutes = eval.cooldownRemainingMinutes;
        outcome.actionsUsedToday = actionsToday;
        outcome.dailyCap = dailyCap;
        outcome.message = eval.message;

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        long now = System.currentTimeMillis();

        if (eval.status == VerificationOutcome.Status.APPROVED) {
            db.beginTransaction();
            try {
                String today = todayIso();
                int nextStreak = VerificationRewardEngine.computeNextStreak(user.streakCount, user.lastActionDate, today);
                int newCumCoins = user.cumulativeCoins + coinValue;
                int newScore = user.civicScore + coinValue;
                int newBalance = user.walletBalance + coinValue;
                int newActions = user.verifiedActionsCount + 1;
                String oldTier = user.tier;
                String newTier = User.computeTier(newCumCoins);
                boolean tierUp = !newTier.equals(oldTier);

                ContentValues ucv = new ContentValues();
                ucv.put("civic_score", newScore);
                ucv.put("cumulative_coins", newCumCoins);
                ucv.put("wallet_balance", newBalance);
                ucv.put("streak_count", nextStreak);
                ucv.put("last_action_date", today);
                ucv.put("verified_actions_count", newActions);
                ucv.put("tier", newTier);
                db.update("users", ucv, "id = ?", new String[]{String.valueOf(userId)});

                ContentValues ev = new ContentValues();
                ev.put("event_code", eventCode);
                ev.put("user_id", userId);
                if (scanId > 0) ev.put("scan_id", scanId);
                ev.put("bin_id", bin.id);
                ev.put("event_type", eventType);
                ev.put("waste_category", categoryKey);
                ev.put("user_lat", userLat);
                ev.put("user_lng", userLng);
                ev.put("distance_meters", input.distanceMeters);
                ev.put("fraud_score", eval.fraudScore);
                ev.put("coins_awarded", coinValue);
                ev.put("status", "APPROVED");
                ev.put("created_at", now);
                ev.put("notes", categoryKey.toUpperCase(Locale.US) + " deposit at " + bin.name);
                db.insert("verification_events", null, ev);

                if (scanId > 0) {
                    ContentValues scv = new ContentValues();
                    scv.put("status", "VERIFIED");
                    db.update("trash_scans", scv, "id = ?", new String[]{String.valueOf(scanId)});
                }

                String catLabel = capitalize(categoryKey) + " Deposit";
                insertTransactionInternal(db, userId, "CREDIT", coinValue, catLabel, bin.name, now);
                insertNotificationInternal(db, userId, "COIN_CREDIT",
                        "+" + coinValue + " CivicCoins credited for " + capitalize(categoryKey) + " at " + bin.name + ".", now);

                if (tierUp) {
                    insertNotificationInternal(db, userId, "TIER_UNLOCK",
                            "Tier Unlocked! You reached " + newTier + " Tier on your CivicCard.", now);
                }

                // Update joined challenges matching category (FR-8.2, FR-8.3)
                incrementChallengesOnVerifiedAction(db, userId, categoryKey, now);

                db.setTransactionSuccessful();

                outcome.coinsCredited = coinValue;
                outcome.tierUpgraded = tierUp;
                outcome.newTier = newTier;
                outcome.updatedBalance = newBalance;
                outcome.actionsUsedToday = actionsToday + 1;
                outcome.message = "+" + coinValue + " CivicCoins credited for " + capitalize(categoryKey) + " at " + bin.name + ".";

                NotificationHelper.notifyCoinCredit(appContext, user, outcome.message);

                // ── FR-12.2 / FR-12.3 — Smart AI-driven notifications ─────────
                // SmartNotificationAI analyses streak risk, tier-ups, etc.
                // and returns only the notifications that are actually needed.
                User refreshed = getUserById(userId);
                if (refreshed != null) {
                    java.util.List<SmartNotificationAI.SmartNotification> smartNots =
                            SmartNotificationAI.getInstance().evaluate(
                                    refreshed,
                                    oldTier,          // tier before this action
                                    null,             // badge name (null = no new badge this event)
                                    null,             // challenge name (handled separately)
                                    false);           // leaderboard rank change (async)

                    for (SmartNotificationAI.SmartNotification sn : smartNots) {
                        if (sn.sendPush) {
                            if (sn.type == SmartNotificationAI.NotificationType.TIER_UNLOCKED) {
                                NotificationHelper.notifyTierUpgrade(appContext, refreshed);
                            } else if (sn.type == SmartNotificationAI.NotificationType.STREAK_AT_RISK) {
                                NotificationHelper.scheduleStreakAlert(appContext, refreshed, sn.delayMinutes);
                            }
                        }
                    }
                }
            } finally {
                db.endTransaction();
            }
        } else if (eval.status == VerificationOutcome.Status.FLAGGED_FOR_REVIEW) {
            ContentValues ev = new ContentValues();
            ev.put("event_code", eventCode);
            ev.put("user_id", userId);
            if (scanId > 0) ev.put("scan_id", scanId);
            if (bin != null) ev.put("bin_id", bin.id);
            ev.put("event_type", eventType);
            ev.put("waste_category", categoryKey);
            ev.put("user_lat", userLat);
            ev.put("user_lng", userLng);
            ev.put("distance_meters", input.distanceMeters);
            ev.put("fraud_score", eval.fraudScore);
            ev.put("flag_reason", eval.flagReason);
            ev.put("coins_awarded", coinValue);
            ev.put("status", "FLAGGED");
            ev.put("created_at", now);
            ev.put("notes", "Auto-routed by anti-fraud engine");
            db.insert("verification_events", null, ev);
            insertNotificationInternal(db, userId, "SYSTEM",
                    "Deposit " + eventCode + " held for moderator review (" + eval.flagReason + ").", now);
        }

        return outcome;
    }

    public VerificationOutcome submitMissionOrPhotoVerification(long userId, long challengeId, String eventType,
                                                              double lat, double lng, String photoUri,
                                                              String notes, int rewardCoins) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String eventCode = "EV-" + (10000 + random.nextInt(89999));
        long now = System.currentTimeMillis();
        ContentValues ev = new ContentValues();
        ev.put("event_code", eventCode);
        ev.put("user_id", userId);
        if (challengeId > 0) ev.put("challenge_id", challengeId);
        ev.put("event_type", eventType);
        ev.put("user_lat", lat);
        ev.put("user_lng", lng);
        ev.put("distance_meters", 4.0);
        ev.put("fraud_score", 0);
        ev.put("flag_reason", "CLEANUP_EVENT".equals(eventType) ? "Event Check-in Verification" : "Partner/Admin Photo Proof");
        ev.put("coins_awarded", rewardCoins);
        ev.put("photo_uri", photoUri);
        ev.put("notes", notes);
        ev.put("status", "FLAGGED"); // Appears in moderator/partner review queue per FR-4.7
        ev.put("created_at", now);
        db.insert("verification_events", null, ev);

        insertNotificationInternal(db, userId, "SYSTEM",
                "Mission proof " + eventCode + " submitted for Admin/Partner review (+" + rewardCoins + " pending).", now);

        VerificationOutcome outcome = new VerificationOutcome();
        outcome.status = VerificationOutcome.Status.PENDING_PARTNER_REVIEW;
        outcome.eventCode = eventCode;
        outcome.coinsCredited = rewardCoins;
        outcome.message = "Submitted for event/partner verification (" + eventCode + "). Bonus CivicCoins will credit once approved.";
        return outcome;
    }

    // ==================== WALLET, MARKETPLACE & DONATIONS (FR-5.1 to FR-5.5, FR-9.1 to FR-9.4) ====================

    public List<RewardItem> getActiveRewards() {
        List<RewardItem> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM rewards WHERE is_active = 1 ORDER BY coin_cost ASC", null)) {
            while (c.moveToNext()) {
                RewardItem r = new RewardItem();
                r.id = c.getLong(c.getColumnIndexOrThrow("id"));
                r.title = c.getString(c.getColumnIndexOrThrow("title"));
                r.partnerName = c.getString(c.getColumnIndexOrThrow("partner_name"));
                r.category = c.getString(c.getColumnIndexOrThrow("category"));
                r.description = c.getString(c.getColumnIndexOrThrow("description"));
                r.coinCost = c.getInt(c.getColumnIndexOrThrow("coin_cost"));
                r.inventoryTotal = c.getInt(c.getColumnIndexOrThrow("inventory_total"));
                r.inventoryRemaining = c.getInt(c.getColumnIndexOrThrow("inventory_remaining"));
                r.perUserLimit = c.getInt(c.getColumnIndexOrThrow("per_user_limit"));
                r.validUntil = c.getString(c.getColumnIndexOrThrow("valid_until"));
                r.isActive = c.getInt(c.getColumnIndexOrThrow("is_active")) == 1;
                list.add(r);
            }
        }
        return list;
    }

    public List<WalletTransaction> getUserTransactions(long userId) {
        List<WalletTransaction> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT * FROM wallet_transactions WHERE user_id = ? ORDER BY created_at DESC",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                WalletTransaction tx = new WalletTransaction();
                tx.id = c.getLong(c.getColumnIndexOrThrow("id"));
                tx.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
                tx.txType = c.getString(c.getColumnIndexOrThrow("tx_type"));
                tx.amount = c.getInt(c.getColumnIndexOrThrow("amount"));
                tx.title = c.getString(c.getColumnIndexOrThrow("title"));
                tx.sourceDetail = c.getString(c.getColumnIndexOrThrow("source_detail"));
                tx.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
                list.add(tx);
            }
        }
        return list;
    }

    public List<CommunityCause> getCommunityCauses() {
        List<CommunityCause> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM community_causes ORDER BY id ASC", null)) {
            while (c.moveToNext()) {
                CommunityCause cc = new CommunityCause();
                cc.id = c.getLong(c.getColumnIndexOrThrow("id"));
                cc.title = c.getString(c.getColumnIndexOrThrow("title"));
                cc.description = c.getString(c.getColumnIndexOrThrow("description"));
                cc.goalCoins = c.getInt(c.getColumnIndexOrThrow("goal_coins"));
                cc.raisedCoins = c.getInt(c.getColumnIndexOrThrow("raised_coins"));
                cc.unitCoins = c.getInt(c.getColumnIndexOrThrow("unit_coins"));
                list.add(cc);
            }
        }
        return list;
    }

    /**
     * Atomically redeems a reward, prevents negative wallet balance (FR-5.5), checks stock & limits (FR-9.2, FR-9.3).
     */
    public RedemptionVoucher redeemReward(long userId, long rewardId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            User user = getUserById(userId);
            if (user == null) return null;

            RewardItem reward = null;
            try (Cursor rc = db.rawQuery("SELECT * FROM rewards WHERE id = ? AND is_active = 1",
                    new String[]{String.valueOf(rewardId)})) {
                if (rc.moveToFirst()) {
                    reward = new RewardItem();
                    reward.id = rc.getLong(rc.getColumnIndexOrThrow("id"));
                    reward.title = rc.getString(rc.getColumnIndexOrThrow("title"));
                    reward.partnerName = rc.getString(rc.getColumnIndexOrThrow("partner_name"));
                    reward.coinCost = rc.getInt(rc.getColumnIndexOrThrow("coin_cost"));
                    reward.inventoryRemaining = rc.getInt(rc.getColumnIndexOrThrow("inventory_remaining"));
                    reward.perUserLimit = rc.getInt(rc.getColumnIndexOrThrow("per_user_limit"));
                    reward.validUntil = rc.getString(rc.getColumnIndexOrThrow("valid_until"));
                }
            }
            if (reward == null || reward.inventoryRemaining <= 0) return null;
            if (user.walletBalance < reward.coinCost) return null; // FR-5.5

            // Check per-user limit (FR-9.4)
            int userCount = 0;
            try (Cursor uc = db.rawQuery(
                    "SELECT COUNT(*) FROM redemption_vouchers WHERE user_id = ? AND reward_id = ?",
                    new String[]{String.valueOf(userId), String.valueOf(rewardId)})) {
                if (uc.moveToFirst()) userCount = uc.getInt(0);
            }
            if (userCount >= reward.perUserLimit) return null;

            int newBalance = user.walletBalance - reward.coinCost;
            ContentValues ucv = new ContentValues();
            ucv.put("wallet_balance", newBalance);
            db.update("users", ucv, "id = ?", new String[]{String.valueOf(userId)});

            ContentValues rcv = new ContentValues();
            rcv.put("inventory_remaining", reward.inventoryRemaining - 1);
            db.update("rewards", rcv, "id = ?", new String[]{String.valueOf(rewardId)});

            long now = System.currentTimeMillis();
            String code = "CX-VCH-" + (10000 + random.nextInt(89999));
            ContentValues vcv = new ContentValues();
            vcv.put("voucher_code", code);
            vcv.put("user_id", userId);
            vcv.put("reward_id", rewardId);
            vcv.put("reward_title", reward.title);
            vcv.put("partner_name", reward.partnerName);
            vcv.put("coins_deducted", reward.coinCost);
            vcv.put("valid_until", reward.validUntil);
            vcv.put("status", "ACTIVE");
            vcv.put("redeemed_at", now);
            long vid = db.insert("redemption_vouchers", null, vcv);

            insertTransactionInternal(db, userId, "DEBIT_REDEEM", reward.coinCost,
                    reward.title, "Redeemed • " + code, now);
            insertNotificationInternal(db, userId, "SYSTEM",
                    "Voucher " + code + " issued for " + reward.title + " (-" + reward.coinCost + " Coins).", now);

            db.setTransactionSuccessful();
            return getVoucherById(vid);
        } finally {
            db.endTransaction();
        }
    }

    public RedemptionVoucher getVoucherById(long voucherId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM redemption_vouchers WHERE id = ?",
                new String[]{String.valueOf(voucherId)})) {
            if (c.moveToFirst()) return readVoucher(c);
        }
        return null;
    }

    public List<RedemptionVoucher> getUserVouchers(long userId) {
        List<RedemptionVoucher> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM redemption_vouchers WHERE user_id = ? ORDER BY redeemed_at DESC",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) list.add(readVoucher(c));
        }
        return list;
    }

    public boolean donateToCause(long userId, long causeId, int amount) {
        if (amount <= 0) return false;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            User user = getUserById(userId);
            if (user == null || user.walletBalance < amount) return false; // FR-5.5

            String causeTitle = "Community Pool";
            int raised = 0;
            try (Cursor cc = db.rawQuery("SELECT title, raised_coins FROM community_causes WHERE id = ?",
                    new String[]{String.valueOf(causeId)})) {
                if (!cc.moveToFirst()) return false;
                causeTitle = cc.getString(0);
                raised = cc.getInt(1);
            }

            ContentValues ucv = new ContentValues();
            ucv.put("wallet_balance", user.walletBalance - amount);
            db.update("users", ucv, "id = ?", new String[]{String.valueOf(userId)});

            ContentValues ccv = new ContentValues();
            ccv.put("raised_coins", raised + amount);
            db.update("community_causes", ccv, "id = ?", new String[]{String.valueOf(causeId)});

            long now = System.currentTimeMillis();
            insertTransactionInternal(db, userId, "DEBIT_DONATE", amount, causeTitle, "Community Pool Donation", now);
            insertNotificationInternal(db, userId, "SYSTEM",
                    "Donated " + amount + " CivicCoins to " + causeTitle + ".", now);

            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    // ==================== LEADERBOARDS & CHALLENGES (FR-6.1 to FR-6.7, FR-8.1 to FR-8.5) ====================

    public List<LeaderboardEntry> getLeaderboard(String period, String scope, String leagueFilter, long currentUserId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        User me = getUserById(currentUserId);
        long now = System.currentTimeMillis();
        long sinceMs = 0L;
        if ("DAILY".equals(period)) sinceMs = getStartOfTodayMs();
        else if ("WEEKLY".equals(period)) sinceMs = now - 7L * 24L * 3600_000L;
        else if ("MONTHLY".equals(period)) sinceMs = now - 30L * 24L * 3600_000L;

        // Precompute period coin sums from verification_events
        Map<Long, Integer> periodSums = new HashMap<>();
        if (sinceMs > 0L) {
            try (Cursor ec = db.rawQuery(
                    "SELECT user_id, COALESCE(SUM(coins_awarded), 0) FROM verification_events " +
                            "WHERE status = 'APPROVED' AND created_at >= ? GROUP BY user_id",
                    new String[]{String.valueOf(sinceMs)})) {
                while (ec.moveToNext()) {
                    periodSums.put(ec.getLong(0), ec.getInt(1));
                }
            }
        }

        List<Long> friendIds = new ArrayList<>();
        if ("FRIENDS".equals(scope)) {
            friendIds.add(currentUserId);
            try (Cursor fc = db.rawQuery("SELECT friend_user_id FROM friends WHERE user_id = ?",
                    new String[]{String.valueOf(currentUserId)})) {
                while (fc.moveToNext()) friendIds.add(fc.getLong(0));
            }
        }

        List<LeaderboardEntry> entries = new ArrayList<>();
        try (Cursor uc = db.rawQuery("SELECT * FROM users WHERE role = 'CITIZEN' AND status != 'BANNED'", null)) {
            while (uc.moveToNext()) {
                User u = readUser(uc);
                if (!matchesScope(u, me, scope, friendIds)) continue;
                if (leagueFilter != null && !"ALL".equalsIgnoreCase(leagueFilter)
                        && !leagueFilter.equalsIgnoreCase(u.tier)) continue;

                LeaderboardEntry e = new LeaderboardEntry();
                e.userId = u.id;
                e.civicId = u.civicId;
                e.fullName = u.fullName;
                e.tier = u.tier;
                e.streakCount = u.streakCount;
                e.civicScore = u.civicScore;
                e.locationArea = u.locationArea;
                e.isCurrentUser = (u.id == currentUserId);
                if ("ALL_TIME".equals(period)) {
                    e.periodCoins = u.civicScore;
                } else {
                    int earned = periodSums.containsKey(u.id) ? periodSums.get(u.id) : 0;
                    // Combine event activity with consistent demo baseline if weekly
                    e.periodCoins = earned;
                }
                entries.add(e);
            }
        }

        entries.sort((a, b) -> {
            int cmp = Integer.compare(b.periodCoins, a.periodCoins);
            if (cmp != 0) return cmp;
            return Integer.compare(b.civicScore, a.civicScore);
        });

        for (int i = 0; i < entries.size(); i++) {
            entries.get(i).rank = i + 1;
        }
        return entries;
    }

    private boolean matchesScope(User candidate, User me, String scope, List<Long> friendIds) {
        if (scope == null || "CITY".equals(scope)) return true;
        if ("FRIENDS".equals(scope)) return friendIds.contains(candidate.id);
        if (me == null) return true;
        if ("NEIGHBORHOOD".equals(scope)) return me.locationArea.equalsIgnoreCase(candidate.locationArea);
        if ("UNIVERSITY".equals(scope)) return me.university.equalsIgnoreCase(candidate.university);
        if ("WORKPLACE".equals(scope)) return me.workplace.equalsIgnoreCase(candidate.workplace);
        return true;
    }

    public List<Challenge> getChallengesForUser(long userId) {
        List<Challenge> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT ch.*, uc.progress_count, uc.completed, uc.id AS joined_id, " +
                        "(SELECT COUNT(*) FROM user_challenges ux WHERE ux.challenge_id = ch.id) AS pcount " +
                        "FROM challenges ch LEFT JOIN user_challenges uc ON ch.id = uc.challenge_id AND uc.user_id = ? " +
                        "WHERE ch.is_active = 1 ORDER BY ch.id ASC",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                Challenge ch = new Challenge();
                ch.id = c.getLong(c.getColumnIndexOrThrow("id"));
                ch.title = c.getString(c.getColumnIndexOrThrow("title"));
                ch.scope = c.getString(c.getColumnIndexOrThrow("scope"));
                ch.sponsorName = c.getString(c.getColumnIndexOrThrow("sponsor_name"));
                ch.description = c.getString(c.getColumnIndexOrThrow("description"));
                ch.targetCount = c.getInt(c.getColumnIndexOrThrow("target_count"));
                ch.targetCategory = c.getString(c.getColumnIndexOrThrow("target_category"));
                ch.verificationMode = c.getString(c.getColumnIndexOrThrow("verification_mode"));
                ch.bonusCoins = c.getInt(c.getColumnIndexOrThrow("bonus_coins"));
                ch.endsAtLabel = c.getString(c.getColumnIndexOrThrow("ends_at_label"));
                ch.isActive = c.getInt(c.getColumnIndexOrThrow("is_active")) == 1;
                ch.joined = !c.isNull(c.getColumnIndexOrThrow("joined_id"));
                ch.progressCount = c.isNull(c.getColumnIndexOrThrow("progress_count")) ? 0
                        : c.getInt(c.getColumnIndexOrThrow("progress_count"));
                ch.completed = !c.isNull(c.getColumnIndexOrThrow("completed"))
                        && c.getInt(c.getColumnIndexOrThrow("completed")) == 1;
                ch.participantsCount = c.getInt(c.getColumnIndexOrThrow("pcount"));
                list.add(ch);
            }
        }
        return list;
    }

    public boolean joinChallenge(long userId, long challengeId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("user_id", userId);
        cv.put("challenge_id", challengeId);
        cv.put("progress_count", 0);
        cv.put("completed", 0);
        cv.put("joined_at", System.currentTimeMillis());
        return db.insertWithOnConflict("user_challenges", null, cv, SQLiteDatabase.CONFLICT_IGNORE) > 0;
    }

    // ==================== ADMIN & PARTNER PORTALS (FR-10.1 to FR-10.8, FR-8.1, FR-9.4) ====================

    public Map<String, Integer> getAdminKpis() {
        Map<String, Integer> map = new HashMap<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        map.put("verifiedActions", queryInt(db, "SELECT COALESCE(SUM(verified_actions_count), 0) FROM users WHERE role = 'CITIZEN'"));
        map.put("activeCitizens", queryInt(db, "SELECT COUNT(*) FROM users WHERE role = 'CITIZEN' AND status = 'ACTIVE'"));
        map.put("flaggedQueue", queryInt(db, "SELECT COUNT(*) FROM verification_events WHERE status = 'FLAGGED'"));
        map.put("dumpingReports", queryInt(db, "SELECT COUNT(*) FROM dumping_reports WHERE status = 'PENDING'"));
        return map;
    }

    public List<VerificationEvent> getFlaggedVerificationEvents() {
        List<VerificationEvent> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT ve.*, u.civic_id, cb.name AS bin_name FROM verification_events ve " +
                        "JOIN users u ON ve.user_id = u.id " +
                        "LEFT JOIN civic_bins cb ON ve.bin_id = cb.id " +
                        "WHERE ve.status = 'FLAGGED' ORDER BY ve.created_at DESC", null)) {
            while (c.moveToNext()) {
                VerificationEvent ve = new VerificationEvent();
                ve.id = c.getLong(c.getColumnIndexOrThrow("id"));
                ve.eventCode = c.getString(c.getColumnIndexOrThrow("event_code"));
                ve.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
                ve.userCivicId = c.getString(c.getColumnIndexOrThrow("civic_id"));
                ve.binId = c.isNull(c.getColumnIndexOrThrow("bin_id")) ? 0 : c.getLong(c.getColumnIndexOrThrow("bin_id"));
                ve.binName = c.getString(c.getColumnIndexOrThrow("bin_name"));
                ve.eventType = c.getString(c.getColumnIndexOrThrow("event_type"));
                ve.wasteCategory = c.getString(c.getColumnIndexOrThrow("waste_category"));
                ve.distanceMeters = c.getDouble(c.getColumnIndexOrThrow("distance_meters"));
                ve.fraudScore = c.getInt(c.getColumnIndexOrThrow("fraud_score"));
                ve.flagReason = c.getString(c.getColumnIndexOrThrow("flag_reason"));
                ve.coinsAwarded = c.getInt(c.getColumnIndexOrThrow("coins_awarded"));
                ve.notes = c.getString(c.getColumnIndexOrThrow("notes"));
                ve.status = c.getString(c.getColumnIndexOrThrow("status"));
                ve.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
                list.add(ve);
            }
        }
        return list;
    }

    public boolean decideFlaggedEvent(long eventId, boolean approve, String moderatorName) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            VerificationEvent ve = null;
            try (Cursor c = db.rawQuery("SELECT * FROM verification_events WHERE id = ? AND status = 'FLAGGED'",
                    new String[]{String.valueOf(eventId)})) {
                if (c.moveToFirst()) {
                    ve = new VerificationEvent();
                    ve.id = c.getLong(c.getColumnIndexOrThrow("id"));
                    ve.eventCode = c.getString(c.getColumnIndexOrThrow("event_code"));
                    ve.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
                    ve.coinsAwarded = c.getInt(c.getColumnIndexOrThrow("coins_awarded"));
                    ve.wasteCategory = c.getString(c.getColumnIndexOrThrow("waste_category"));
                    ve.eventType = c.getString(c.getColumnIndexOrThrow("event_type"));
                }
            }
            if (ve == null) return false;

            ContentValues ecv = new ContentValues();
            ecv.put("status", approve ? "APPROVED" : "REJECTED");
            db.update("verification_events", ecv, "id = ?", new String[]{String.valueOf(eventId)});

            long now = System.currentTimeMillis();
            if (approve) {
                User u = getUserById(ve.userId);
                if (u != null) {
                    int newCum = u.cumulativeCoins + ve.coinsAwarded;
                    ContentValues ucv = new ContentValues();
                    ucv.put("civic_score", u.civicScore + ve.coinsAwarded);
                    ucv.put("cumulative_coins", newCum);
                    ucv.put("wallet_balance", u.walletBalance + ve.coinsAwarded);
                    ucv.put("verified_actions_count", u.verifiedActionsCount + 1);
                    ucv.put("tier", User.computeTier(newCum));
                    db.update("users", ucv, "id = ?", new String[]{String.valueOf(u.id)});

                    String label = ve.wasteCategory != null ? capitalize(ve.wasteCategory) + " Deposit" : "Mission Verification";
                    insertTransactionInternal(db, u.id, "CREDIT", ve.coinsAwarded, label, "Moderator Approved (" + ve.eventCode + ")", now);
                    insertNotificationInternal(db, u.id, "COIN_CREDIT",
                            "Moderator approved " + ve.eventCode + ". +" + ve.coinsAwarded + " CivicCoins credited.", now);
                }
            } else {
                insertNotificationInternal(db, ve.userId, "SYSTEM",
                        "Verification event " + ve.eventCode + " was rejected after moderator review.", now);
            }

            insertAuditInternal(db, moderatorName, approve ? "EVENT_APPROVED" : "EVENT_REJECTED",
                    (approve ? "Approved " : "Rejected ") + "verification event " + ve.eventCode, now);
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    public boolean decideDumpingReport(long reportId, String newStatus, String moderatorName) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            String code = "#000";
            long reporterId = 0;
            try (Cursor c = db.rawQuery("SELECT report_code, reporter_user_id FROM dumping_reports WHERE id = ?",
                    new String[]{String.valueOf(reportId)})) {
                if (!c.moveToFirst()) return false;
                code = c.getString(0);
                reporterId = c.getLong(1);
            }
            ContentValues cv = new ContentValues();
            cv.put("status", newStatus);
            db.update("dumping_reports", cv, "id = ?", new String[]{String.valueOf(reportId)});

            long now = System.currentTimeMillis();
            if ("ESCALATED".equals(newStatus) || "APPROVED".equals(newStatus)) {
                User u = getUserById(reporterId);
                if (u != null) {
                    int bonus = 30;
                    int newCum = u.cumulativeCoins + bonus;
                    ContentValues ucv = new ContentValues();
                    ucv.put("civic_score", u.civicScore + bonus);
                    ucv.put("cumulative_coins", newCum);
                    ucv.put("wallet_balance", u.walletBalance + bonus);
                    ucv.put("tier", User.computeTier(newCum));
                    db.update("users", ucv, "id = ?", new String[]{String.valueOf(u.id)});
                    insertTransactionInternal(db, u.id, "CREDIT", bonus, "Dumping Report " + code, "Moderator Verified", now);
                    insertNotificationInternal(db, u.id, "COIN_CREDIT",
                            "Dumping Report " + code + " verified (" + newStatus + "). +30 CivicCoins credited.", now);
                }
            }
            insertAuditInternal(db, moderatorName, "DUMPING_" + newStatus,
                    moderatorName + " marked Dumping Report " + code + " as " + newStatus, now);
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    public long createCivicBin(String binCode, String name, String categories, String binType,
                               double lat, double lng, String area, String moderatorName) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("bin_code", binCode.trim().toUpperCase(Locale.US));
        cv.put("nfc_tag_id", "NFC-" + binCode.trim().toUpperCase(Locale.US));
        cv.put("name", name.trim());
        cv.put("bin_type", binType);
        cv.put("accepted_categories", categories);
        cv.put("latitude", lat);
        cv.put("longitude", lng);
        cv.put("area", area);
        cv.put("is_active", 1);
        long id = db.insert("civic_bins", null, cv);
        if (id > 0) {
            insertAuditInternal(db, moderatorName, "BIN_CREATED", "Created CivicBin " + name + " (" + binCode + ")", System.currentTimeMillis());
        }
        return id;
    }

    public void toggleBinActive(long binId, boolean active, String moderatorName) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("is_active", active ? 1 : 0);
        db.update("civic_bins", cv, "id = ?", new String[]{String.valueOf(binId)});
        insertAuditInternal(db, moderatorName, active ? "BIN_ACTIVATED" : "BIN_DEACTIVATED",
                (active ? "Activated" : "Deactivated") + " CivicBin ID #" + binId, System.currentTimeMillis());
    }

    public boolean updateCategoryCoinValue(String categoryKey, int newCoins, String moderatorName) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        try (Cursor c = db.rawQuery("SELECT min_coin_value, max_coin_value FROM waste_categories_config WHERE category_key = ?",
                new String[]{categoryKey})) {
            if (!c.moveToFirst()) return false;
            int min = c.getInt(0);
            int max = c.getInt(1);
            if (newCoins < min || newCoins > max) return false;
        }
        ContentValues cv = new ContentValues();
        cv.put("coin_value", newCoins);
        db.update("waste_categories_config", cv, "category_key = ?", new String[]{categoryKey});
        insertAuditInternal(db, moderatorName, "COIN_CONFIG",
                "Set " + categoryKey + " coin value to " + newCoins + " CivicCoins", System.currentTimeMillis());
        return true;
    }

    public List<User> getCitizenUsers() {
        List<User> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM users WHERE role = 'CITIZEN' ORDER BY civic_score DESC", null)) {
            while (c.moveToNext()) list.add(readUser(c));
        }
        return list;
    }

    public void updateUserAccountStatus(long targetUserId, String newStatus, String moderatorName) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("status", newStatus);
        db.update("users", cv, "id = ?", new String[]{String.valueOf(targetUserId)});
        insertAuditInternal(db, moderatorName, "USER_" + newStatus,
                "Updated citizen #" + targetUserId + " status to " + newStatus, System.currentTimeMillis());
    }

    public void createSponsoredChallenge(String title, String scope, String sponsorName, int targetCount,
                                         int bonusCoins, String endsAtLabel) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("title", title);
        cv.put("scope", scope);
        cv.put("sponsor_name", sponsorName);
        cv.put("description", "Sponsored by " + sponsorName + " • Target: " + targetCount + " verified actions");
        cv.put("target_count", targetCount);
        cv.put("verification_mode", "AUTO_BIN");
        cv.put("bonus_coins", bonusCoins);
        cv.put("ends_at_label", endsAtLabel);
        cv.put("is_active", 1);
        db.insert("challenges", null, cv);

        // Notify citizens (FR-12.4)
        long now = System.currentTimeMillis();
        try (Cursor c = db.rawQuery("SELECT id FROM users WHERE role = 'CITIZEN' AND status = 'ACTIVE'", null)) {
            while (c.moveToNext()) {
                insertNotificationInternal(db, c.getLong(0), "CHALLENGE_NEW",
                        "New " + scope + " challenge: " + title + " (+" + bonusCoins + " CivicCoins).", now);
            }
        }
        insertAuditInternal(db, sponsorName, "CHALLENGE_CREATED", "Published challenge: " + title, now);
    }

    public void updateRewardInventory(long rewardId, int newCost, int newStock, int perUserLimit, String actor) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("coin_cost", newCost);
        cv.put("inventory_remaining", newStock);
        cv.put("per_user_limit", perUserLimit);
        db.update("rewards", cv, "id = ?", new String[]{String.valueOf(rewardId)});
        insertAuditInternal(db, actor, "REWARD_CONFIG",
                "Updated reward #" + rewardId + " (" + newCost + " coins, " + newStock + " stock)", System.currentTimeMillis());
    }

    public List<AuditLogEntry> getAuditLogs() {
        List<AuditLogEntry> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM admin_audit_logs ORDER BY created_at DESC", null)) {
            while (c.moveToNext()) {
                AuditLogEntry e = new AuditLogEntry();
                e.id = c.getLong(c.getColumnIndexOrThrow("id"));
                e.actorName = c.getString(c.getColumnIndexOrThrow("actor_name"));
                e.actionType = c.getString(c.getColumnIndexOrThrow("action_type"));
                e.targetSummary = c.getString(c.getColumnIndexOrThrow("target_summary"));
                e.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
                list.add(e);
            }
        }
        return list;
    }

    // ==================== NOTIFICATIONS (FR-12.1 to FR-12.5) ====================

    public List<AppNotification> getUserNotifications(long userId) {
        List<AppNotification> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT * FROM notifications WHERE user_id = ? ORDER BY created_at DESC LIMIT 20",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                AppNotification n = new AppNotification();
                n.id = c.getLong(c.getColumnIndexOrThrow("id"));
                n.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
                n.notifType = c.getString(c.getColumnIndexOrThrow("notif_type"));
                n.message = c.getString(c.getColumnIndexOrThrow("message"));
                n.isRead = c.getInt(c.getColumnIndexOrThrow("is_read")) == 1;
                n.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
                list.add(n);
            }
        }
        return list;
    }

    public int getUnreadNotificationCount(long userId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = 0",
                new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 0;
    }

    public void markAllNotificationsRead(long userId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("is_read", 1);
        db.update("notifications", cv, "user_id = ?", new String[]{String.valueOf(userId)});
    }

    // ==================== INTERNAL HELPERS ====================

    private void incrementChallengesOnVerifiedAction(SQLiteDatabase db, long userId, String categoryKey, long now) {
        try (Cursor c = db.rawQuery(
                "SELECT uc.id, uc.progress_count, ch.target_count, ch.target_category, ch.bonus_coins, ch.title " +
                        "FROM user_challenges uc JOIN challenges ch ON uc.challenge_id = ch.id " +
                        "WHERE uc.user_id = ? AND uc.completed = 0 AND ch.is_active = 1 AND ch.verification_mode = 'AUTO_BIN'",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                long ucId = c.getLong(0);
                int progress = c.getInt(1);
                int target = c.getInt(2);
                String targetCat = c.getString(3);
                int bonus = c.getInt(4);
                String title = c.getString(5);

                if (targetCat == null || targetCat.isEmpty() || targetCat.equalsIgnoreCase(categoryKey)) {
                    int nextProg = progress + 1;
                    boolean done = nextProg >= target;
                    ContentValues cv = new ContentValues();
                    cv.put("progress_count", nextProg);
                    cv.put("completed", done ? 1 : 0);
                    db.update("user_challenges", cv, "id = ?", new String[]{String.valueOf(ucId)});

                    if (done) {
                        db.execSQL("UPDATE users SET wallet_balance = wallet_balance + ?, cumulative_coins = cumulative_coins + ?, civic_score = civic_score + ? WHERE id = ?",
                                new Object[]{bonus, bonus, bonus, userId});
                        insertTransactionInternal(db, userId, "CREDIT", bonus, title + " Bonus", "Challenge Completed", now);
                        insertNotificationInternal(db, userId, "TIER_UNLOCK",
                                "Challenge completed: " + title + "! +" + bonus + " bonus CivicCoins credited.", now);
                    }
                }
            }
        }
    }

    private int countActionsLastHour(long userId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        long oneHourAgo = System.currentTimeMillis() - 3600_000L;
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM verification_events WHERE user_id = ? AND created_at >= ?",
                new String[]{String.valueOf(userId), String.valueOf(oneHourAgo)})) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 0;
    }

    private int getCategoryCoinValue(String categoryKey) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT coin_value FROM waste_categories_config WHERE category_key = ?",
                new String[]{categoryKey})) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 10;
    }

    private String generateUniqueCivicId(SQLiteDatabase db) {
        for (int i = 0; i < 15; i++) {
            String candidate = "CX-2026-" + (1000 + random.nextInt(9000));
            try (Cursor c = db.rawQuery("SELECT id FROM users WHERE civic_id = ?", new String[]{candidate})) {
                if (!c.moveToFirst()) return candidate;
            }
        }
        return "CX-2026-" + (System.currentTimeMillis() % 10000);
    }

    private void insertTransactionInternal(SQLiteDatabase db, long userId, String type, int amount,
                                           String title, String source, long ts) {
        ContentValues cv = new ContentValues();
        cv.put("user_id", userId);
        cv.put("tx_type", type);
        cv.put("amount", amount);
        cv.put("title", title);
        cv.put("source_detail", source);
        cv.put("created_at", ts);
        db.insert("wallet_transactions", null, cv);
    }

    private void insertNotificationInternal(SQLiteDatabase db, long userId, String type, String msg, long ts) {
        ContentValues cv = new ContentValues();
        cv.put("user_id", userId);
        cv.put("notif_type", type);
        cv.put("message", msg);
        cv.put("is_read", 0);
        cv.put("created_at", ts);
        db.insert("notifications", null, cv);
    }

    private void insertAuditInternal(SQLiteDatabase db, String actor, String action, String summary, long ts) {
        ContentValues cv = new ContentValues();
        cv.put("actor_name", actor);
        cv.put("action_type", action);
        cv.put("target_summary", summary);
        cv.put("created_at", ts);
        db.insert("admin_audit_logs", null, cv);
    }

    private int queryInt(SQLiteDatabase db, String sql) {
        try (Cursor c = db.rawQuery(sql, null)) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 0;
    }

    private User readUser(Cursor c) {
        User u = new User();
        u.id = c.getLong(c.getColumnIndexOrThrow("id"));
        u.civicId = c.getString(c.getColumnIndexOrThrow("civic_id"));
        u.fullName = c.getString(c.getColumnIndexOrThrow("full_name"));
        u.emailOrPhone = c.getString(c.getColumnIndexOrThrow("email_or_phone"));
        u.authProvider = c.getString(c.getColumnIndexOrThrow("auth_provider"));
        u.role = c.getString(c.getColumnIndexOrThrow("role"));
        u.locationArea = c.getString(c.getColumnIndexOrThrow("location_area"));
        u.university = c.getString(c.getColumnIndexOrThrow("university"));
        u.workplace = c.getString(c.getColumnIndexOrThrow("workplace"));
        u.contactInfo = c.getString(c.getColumnIndexOrThrow("contact_info"));
        u.avatarUri = c.getString(c.getColumnIndexOrThrow("avatar_uri"));
        u.civicScore = c.getInt(c.getColumnIndexOrThrow("civic_score"));
        u.cumulativeCoins = c.getInt(c.getColumnIndexOrThrow("cumulative_coins"));
        u.walletBalance = c.getInt(c.getColumnIndexOrThrow("wallet_balance"));
        u.streakCount = c.getInt(c.getColumnIndexOrThrow("streak_count"));
        u.lastActionDate = c.getString(c.getColumnIndexOrThrow("last_action_date"));
        u.verifiedActionsCount = c.getInt(c.getColumnIndexOrThrow("verified_actions_count"));
        u.tier = c.getString(c.getColumnIndexOrThrow("tier"));
        u.status = c.getString(c.getColumnIndexOrThrow("status"));
        u.pushEnabled = c.getInt(c.getColumnIndexOrThrow("push_enabled")) == 1;
        u.emailEnabled = c.getInt(c.getColumnIndexOrThrow("email_enabled")) == 1;
        u.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        // firebase_uid column added in DB v2 — may be absent in old cursors
        int fbUidIdx = c.getColumnIndex("firebase_uid");
        if (fbUidIdx >= 0) u.firebaseUid = c.getString(fbUidIdx);
        return u;
    }

    private CivicBin readBin(Cursor c) {
        CivicBin b = new CivicBin();
        b.id = c.getLong(c.getColumnIndexOrThrow("id"));
        b.binCode = c.getString(c.getColumnIndexOrThrow("bin_code"));
        b.nfcTagId = c.getString(c.getColumnIndexOrThrow("nfc_tag_id"));
        b.name = c.getString(c.getColumnIndexOrThrow("name"));
        b.binType = c.getString(c.getColumnIndexOrThrow("bin_type"));
        b.acceptedCategories = c.getString(c.getColumnIndexOrThrow("accepted_categories"));
        b.latitude = c.getDouble(c.getColumnIndexOrThrow("latitude"));
        b.longitude = c.getDouble(c.getColumnIndexOrThrow("longitude"));
        b.area = c.getString(c.getColumnIndexOrThrow("area"));
        b.isActive = c.getInt(c.getColumnIndexOrThrow("is_active")) == 1;
        return b;
    }

    private RedemptionVoucher readVoucher(Cursor c) {
        RedemptionVoucher v = new RedemptionVoucher();
        v.id = c.getLong(c.getColumnIndexOrThrow("id"));
        v.voucherCode = c.getString(c.getColumnIndexOrThrow("voucher_code"));
        v.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
        v.rewardId = c.getLong(c.getColumnIndexOrThrow("reward_id"));
        v.rewardTitle = c.getString(c.getColumnIndexOrThrow("reward_title"));
        v.partnerName = c.getString(c.getColumnIndexOrThrow("partner_name"));
        v.coinsDeducted = c.getInt(c.getColumnIndexOrThrow("coins_deducted"));
        v.validUntil = c.getString(c.getColumnIndexOrThrow("valid_until"));
        v.status = c.getString(c.getColumnIndexOrThrow("status"));
        v.redeemedAt = c.getLong(c.getColumnIndexOrThrow("redeemed_at"));
        return v;
    }

    private String todayIso() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private long getStartOfTodayMs() {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0);
        cal.set(java.util.Calendar.MINUTE, 0);
        cal.set(java.util.Calendar.SECOND, 0);
        cal.set(java.util.Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.substring(0, 1).toUpperCase(Locale.US) + s.substring(1);
    }

    public static String formatRelativeTime(long timestampMs) {
        long diffMin = Math.max(0, (System.currentTimeMillis() - timestampMs) / 60_000L);
        if (diffMin < 1) return "Just now";
        if (diffMin < 60) return diffMin + "m ago";
        long diffHr = diffMin / 60;
        if (diffHr < 24) return diffHr + "h ago";
        return new SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(new Date(timestampMs));
    }
}
