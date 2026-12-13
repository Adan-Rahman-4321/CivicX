package com.civicx.app.backend;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Relational SQLite database for CivicX covering all FRD P0, P1, and P2 modules.
 */
public class CivicXDatabaseHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "civicx_platform.db";
    private static final int DB_VERSION = 2;

    private static volatile CivicXDatabaseHelper instance;

    public static synchronized CivicXDatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new CivicXDatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    private CivicXDatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        createTables(db);
        seedInitialData(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1 → 2: add firebase_uid column (non-destructive migration)
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE users ADD COLUMN firebase_uid TEXT");
            } catch (Exception ignored) {
                // Column may already exist on some devices — safe to ignore
            }
            // If further upgrade needed in future, add more blocks below
            if (oldVersion == 1 && newVersion == 2) return;
        }
        // Full reset for any other upgrade path
        db.execSQL("DROP TABLE IF EXISTS admin_audit_logs");
        db.execSQL("DROP TABLE IF EXISTS notifications");
        db.execSQL("DROP TABLE IF EXISTS dumping_reports");
        db.execSQL("DROP TABLE IF EXISTS cleanup_events");
        db.execSQL("DROP TABLE IF EXISTS user_challenges");
        db.execSQL("DROP TABLE IF EXISTS challenges");
        db.execSQL("DROP TABLE IF EXISTS community_causes");
        db.execSQL("DROP TABLE IF EXISTS redemption_vouchers");
        db.execSQL("DROP TABLE IF EXISTS rewards");
        db.execSQL("DROP TABLE IF EXISTS wallet_transactions");
        db.execSQL("DROP TABLE IF EXISTS verification_events");
        db.execSQL("DROP TABLE IF EXISTS trash_scans");
        db.execSQL("DROP TABLE IF EXISTS civic_bins");
        db.execSQL("DROP TABLE IF EXISTS waste_categories_config");
        db.execSQL("DROP TABLE IF EXISTS friends");
        db.execSQL("DROP TABLE IF EXISTS system_config");
        db.execSQL("DROP TABLE IF EXISTS users");
        onCreate(db);
    }

    private void createTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE users (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "civic_id TEXT UNIQUE NOT NULL," +
                "full_name TEXT NOT NULL," +
                "email_or_phone TEXT UNIQUE NOT NULL," +
                "password_hash TEXT NOT NULL," +
                "auth_provider TEXT NOT NULL DEFAULT 'EMAIL'," +
                "role TEXT NOT NULL DEFAULT 'CITIZEN'," +
                "location_area TEXT NOT NULL DEFAULT 'Oak Park District'," +
                "university TEXT NOT NULL DEFAULT 'Metro State University'," +
                "workplace TEXT NOT NULL DEFAULT 'GreenTech Hub'," +
                "contact_info TEXT," +
                "avatar_uri TEXT," +
                "civic_score INTEGER NOT NULL DEFAULT 0," +
                "cumulative_coins INTEGER NOT NULL DEFAULT 0," +
                "wallet_balance INTEGER NOT NULL DEFAULT 0 CHECK (wallet_balance >= 0)," +
                "streak_count INTEGER NOT NULL DEFAULT 0," +
                "last_action_date TEXT," +
                "verified_actions_count INTEGER NOT NULL DEFAULT 0," +
                "tier TEXT NOT NULL DEFAULT 'Bronze'," +
                "status TEXT NOT NULL DEFAULT 'ACTIVE'," +
                "push_enabled INTEGER NOT NULL DEFAULT 1," +
                "email_enabled INTEGER NOT NULL DEFAULT 1," +
                "created_at INTEGER NOT NULL," +
                "firebase_uid TEXT" +
                ")");

        db.execSQL("CREATE TABLE friends (" +
                "user_id INTEGER NOT NULL," +
                "friend_user_id INTEGER NOT NULL," +
                "PRIMARY KEY (user_id, friend_user_id)," +
                "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE," +
                "FOREIGN KEY(friend_user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")");

        db.execSQL("CREATE TABLE waste_categories_config (" +
                "category_key TEXT PRIMARY KEY," +
                "display_name TEXT NOT NULL," +
                "bin_guidance TEXT NOT NULL," +
                "coin_value INTEGER NOT NULL," +
                "min_coin_value INTEGER NOT NULL," +
                "max_coin_value INTEGER NOT NULL" +
                ")");

        db.execSQL("CREATE TABLE civic_bins (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "bin_code TEXT UNIQUE NOT NULL," +
                "nfc_tag_id TEXT," +
                "name TEXT NOT NULL," +
                "bin_type TEXT NOT NULL," +
                "accepted_categories TEXT NOT NULL," +
                "latitude REAL NOT NULL," +
                "longitude REAL NOT NULL," +
                "area TEXT NOT NULL," +
                "is_active INTEGER NOT NULL DEFAULT 1" +
                ")");

        db.execSQL("CREATE TABLE trash_scans (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "user_id INTEGER NOT NULL," +
                "photo_uri TEXT," +
                "category_key TEXT NOT NULL," +
                "estimated_coins INTEGER NOT NULL," +
                "guidance TEXT NOT NULL," +
                "status TEXT NOT NULL DEFAULT 'PENDING_VERIFY'," +
                "created_at INTEGER NOT NULL," +
                "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")");

        db.execSQL("CREATE TABLE verification_events (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "event_code TEXT UNIQUE NOT NULL," +
                "user_id INTEGER NOT NULL," +
                "scan_id INTEGER," +
                "bin_id INTEGER," +
                "challenge_id INTEGER," +
                "event_type TEXT NOT NULL," +
                "waste_category TEXT," +
                "user_lat REAL NOT NULL," +
                "user_lng REAL NOT NULL," +
                "distance_meters REAL NOT NULL," +
                "fraud_score INTEGER NOT NULL DEFAULT 0," +
                "flag_reason TEXT," +
                "coins_awarded INTEGER NOT NULL DEFAULT 0," +
                "photo_uri TEXT," +
                "notes TEXT," +
                "status TEXT NOT NULL," +
                "created_at INTEGER NOT NULL," +
                "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")");

        db.execSQL("CREATE TABLE wallet_transactions (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "user_id INTEGER NOT NULL," +
                "tx_type TEXT NOT NULL," +
                "amount INTEGER NOT NULL CHECK (amount >= 0)," +
                "title TEXT NOT NULL," +
                "source_detail TEXT NOT NULL," +
                "created_at INTEGER NOT NULL," +
                "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")");

        db.execSQL("CREATE TABLE rewards (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "title TEXT NOT NULL," +
                "partner_name TEXT NOT NULL," +
                "category TEXT NOT NULL," +
                "description TEXT NOT NULL," +
                "coin_cost INTEGER NOT NULL," +
                "inventory_total INTEGER NOT NULL," +
                "inventory_remaining INTEGER NOT NULL," +
                "per_user_limit INTEGER NOT NULL DEFAULT 2," +
                "valid_until TEXT NOT NULL," +
                "is_active INTEGER NOT NULL DEFAULT 1" +
                ")");

        db.execSQL("CREATE TABLE redemption_vouchers (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "voucher_code TEXT UNIQUE NOT NULL," +
                "user_id INTEGER NOT NULL," +
                "reward_id INTEGER NOT NULL," +
                "reward_title TEXT NOT NULL," +
                "partner_name TEXT NOT NULL," +
                "coins_deducted INTEGER NOT NULL," +
                "valid_until TEXT NOT NULL," +
                "status TEXT NOT NULL DEFAULT 'ACTIVE'," +
                "redeemed_at INTEGER NOT NULL," +
                "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE," +
                "FOREIGN KEY(reward_id) REFERENCES rewards(id) ON DELETE CASCADE" +
                ")");

        db.execSQL("CREATE TABLE community_causes (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "title TEXT NOT NULL," +
                "description TEXT NOT NULL," +
                "goal_coins INTEGER NOT NULL," +
                "raised_coins INTEGER NOT NULL DEFAULT 0," +
                "unit_coins INTEGER NOT NULL DEFAULT 200" +
                ")");

        db.execSQL("CREATE TABLE challenges (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "title TEXT NOT NULL," +
                "scope TEXT NOT NULL," +
                "sponsor_name TEXT NOT NULL," +
                "description TEXT NOT NULL," +
                "target_count INTEGER NOT NULL," +
                "target_category TEXT," +
                "verification_mode TEXT NOT NULL," +
                "bonus_coins INTEGER NOT NULL," +
                "ends_at_label TEXT NOT NULL," +
                "is_active INTEGER NOT NULL DEFAULT 1" +
                ")");

        db.execSQL("CREATE TABLE user_challenges (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "user_id INTEGER NOT NULL," +
                "challenge_id INTEGER NOT NULL," +
                "progress_count INTEGER NOT NULL DEFAULT 0," +
                "completed INTEGER NOT NULL DEFAULT 0," +
                "joined_at INTEGER NOT NULL," +
                "UNIQUE(user_id, challenge_id)," +
                "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE," +
                "FOREIGN KEY(challenge_id) REFERENCES challenges(id) ON DELETE CASCADE" +
                ")");

        db.execSQL("CREATE TABLE cleanup_events (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "event_code TEXT UNIQUE NOT NULL," +
                "title TEXT NOT NULL," +
                "host_name TEXT NOT NULL," +
                "schedule_label TEXT NOT NULL," +
                "location_name TEXT NOT NULL," +
                "latitude REAL NOT NULL," +
                "longitude REAL NOT NULL," +
                "reward_coins INTEGER NOT NULL" +
                ")");

        db.execSQL("CREATE TABLE dumping_reports (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "report_code TEXT UNIQUE NOT NULL," +
                "reporter_user_id INTEGER NOT NULL," +
                "location_label TEXT NOT NULL," +
                "latitude REAL NOT NULL," +
                "longitude REAL NOT NULL," +
                "photo_uri TEXT," +
                "description TEXT," +
                "status TEXT NOT NULL DEFAULT 'PENDING'," +
                "created_at INTEGER NOT NULL," +
                "FOREIGN KEY(reporter_user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")");

        db.execSQL("CREATE TABLE notifications (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "user_id INTEGER NOT NULL," +
                "notif_type TEXT NOT NULL," +
                "message TEXT NOT NULL," +
                "is_read INTEGER NOT NULL DEFAULT 0," +
                "created_at INTEGER NOT NULL," +
                "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")");

        db.execSQL("CREATE TABLE admin_audit_logs (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "actor_name TEXT NOT NULL," +
                "action_type TEXT NOT NULL," +
                "target_summary TEXT NOT NULL," +
                "created_at INTEGER NOT NULL" +
                ")");

        db.execSQL("CREATE TABLE system_config (" +
                "config_key TEXT PRIMARY KEY," +
                "config_value TEXT NOT NULL" +
                ")");
    }

    private void seedInitialData(SQLiteDatabase db) {
        long now = System.currentTimeMillis();
        long hour = 3600_000L;
        long day = 24L * hour;
        String todayStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(now));

        // 1. System configuration (FR-4.2, FR-4.3, FR-4.6, FR-6.5)
        insertConfig(db, "proximity_radius_m", "15");
        insertConfig(db, "cooldown_minutes", "15");
        insertConfig(db, "daily_action_cap", "10");
        insertConfig(db, "season_id", "2026-Q4");

        // 2. Seed users (Citizen primary, peers, Admin Moderator, Partner Sponsor)
        long adanId = insertUser(db, "CX-2026-8419", "Adan Rahman", "adan.rahman@civicx.org",
                "civicx123", "EMAIL", "CITIZEN", "Oak Park District", "Metro State University",
                "GreenTech Hub", 6420, 6420, 1840, 14, todayStr, 318, "Gold", "ACTIVE", now - 90 * day);

        long mayaId = insertUser(db, "CX-2026-1024", "Maya Lin", "maya.lin@civicx.org",
                "civicx123", "EMAIL", "CITIZEN", "Oak Park District", "Metro State University",
                "CivicLab", 21400, 21400, 4250, 21, todayStr, 892, "Diamond", "ACTIVE", now - 120 * day);

        long marcusId = insertUser(db, "CX-2026-3318", "Marcus Vance", "marcus.vance@civicx.org",
                "civicx123", "EMAIL", "CITIZEN", "Oak Park District", "Oak College",
                "GreenTech Hub", 7180, 7180, 1420, 16, todayStr, 354, "Gold", "ACTIVE", now - 80 * day);

        long elenaId = insertUser(db, "CX-2026-5501", "Elena Rostova", "elena.rostova@civicx.org",
                "civicx123", "EMAIL", "CITIZEN", "Oak Park District", "Metro State University",
                "Urban Works", 6890, 6890, 1190, 11, todayStr, 340, "Gold", "ACTIVE", now - 70 * day);

        long flaggedUser1 = insertUser(db, "CX-2026-4102", "Liam Mercer", "liam.mercer@civicx.org",
                "civicx123", "EMAIL", "CITIZEN", "Downtown Metro", "Metro State University",
                "Metro Transit", 1420, 1420, 310, 3, todayStr, 72, "Silver", "ACTIVE", now - 30 * day);

        long flaggedUser2 = insertUser(db, "CX-2026-1984", "Nadia Kouri", "nadia.kouri@civicx.org",
                "civicx123", "EMAIL", "CITIZEN", "Oak Park District", "Oak College",
                "City Library", 920, 920, 215, 2, todayStr, 48, "Bronze", "ACTIVE", now - 25 * day);

        // Admin Moderator (S. Patel) & Partner Sponsor (Metro Transit CSR)
        insertUser(db, "CX-ADM-0001", "S. Patel (Moderator)", "admin@civicx.org",
                "admin123", "EMAIL", "ADMIN", "Oak Park District", "Municipal Ops",
                "City Hall", 0, 0, 0, 0, todayStr, 0, "Diamond", "ACTIVE", now - 180 * day);

        insertUser(db, "PTR-019", "Metro Transit CSR", "partner@civicx.org",
                "partner123", "EMAIL", "PARTNER", "Metro Area", "Metro Transit",
                "Metro Transit CSR", 0, 0, 0, 0, todayStr, 0, "Gold", "ACTIVE", now - 150 * day);

        // Friends for Adan (FR-6.3)
        insertFriend(db, adanId, mayaId);
        insertFriend(db, adanId, marcusId);
        insertFriend(db, adanId, elenaId);

        // 3. Waste Categories (FR-2.2, FR-2.3, FR-2.6, FR-10.3)
        insertCategory(db, "plastic", "Plastic", "Blue Recycling Bin (Rinse & crush bottle)", 15, 5, 30);
        insertCategory(db, "metal", "Metal", "Yellow Metal Bin (Empty aluminum or tin cans)", 20, 10, 40);
        insertCategory(db, "paper", "Paper", "Green Paper Bin (Keep dry, flatten boxes)", 10, 5, 25);
        insertCategory(db, "glass", "Glass", "Teal Glass Bin (Remove cap, no broken shards)", 18, 8, 35);
        insertCategory(db, "general", "General", "Charcoal General Bin (Non-recyclable items)", 5, 1, 15);

        // 4. CivicBins (FR-3.1, FR-3.2, FR-10.1) — coordinates around Oak Park (37.7749, -122.4194)
        long bin14Id = insertBin(db, "BIN-OAK-014", "NFC-OAK-014", "Oak Park Smart Bin #14",
                "QR & NFC", "Plastic, Metal, Glass", 37.77494, -122.41940, "Oak Park District", 1);
        long bin03Id = insertBin(db, "BIN-TRN-003", "NFC-TRN-003", "Transit Hub Bin #03",
                "QR Only", "Paper, Plastic, General", 37.77760, -122.41780, "Oak Park District", 1);
        insertBin(db, "BIN-UNI-007", "NFC-UNI-007", "Campus Quad Bin #07",
                "QR & NFC", "Plastic, Metal, Paper, Glass", 37.77290, -122.42150, "Metro State University", 1);

        // 5. Seed Approved & Flagged Verification Events (for Leaderboard weekly + Admin Queue)
        insertVerificationEvent(db, "EV-90401", adanId, bin14Id, "BIN_QR", "plastic", 37.77492, -122.41939,
                4.2, 5, null, 15, "APPROVED", now - 2 * hour, "PET Plastic deposit");
        insertVerificationEvent(db, "EV-90402", adanId, bin03Id, "BIN_QR", "metal", 37.77758, -122.41782,
                3.1, 5, null, 20, "APPROVED", now - 1 * day, "Aluminum can deposit");
        insertVerificationEvent(db, "EV-90403", mayaId, bin14Id, "BIN_NFC", "metal", 37.77494, -122.41940,
                2.0, 0, null, 1240, "APPROVED", now - 2 * day, "Weekly recycling sprint");
        insertVerificationEvent(db, "EV-90404", marcusId, bin14Id, "BIN_QR", "plastic", 37.77494, -122.41940,
                5.0, 0, null, 985, "APPROVED", now - 2 * day, "Weekly recycling deposits");
        insertVerificationEvent(db, "EV-90405", elenaId, bin03Id, "BIN_QR", "glass", 37.77760, -122.41780,
                6.0, 0, null, 910, "APPROVED", now - 3 * day, "Weekly recycling deposits");

        // Flagged Events for Admin Moderation Queue (FR-4.8, FR-10.5)
        insertVerificationEvent(db, "EV-90412", flaggedUser1, bin03Id, "BIN_QR", "metal", 37.77640, -122.41850,
                140.0, 82, "GPS Drift 140m", 20, "FLAGGED", now - 45 * 60_000L, "Flagged by anti-fraud");
        insertVerificationEvent(db, "EV-90411", flaggedUser2, bin14Id, "BIN_NFC", "plastic", 37.77494, -122.41940,
                6.5, 68, "Rapid Repeat (4m)", 15, "FLAGGED", now - 90 * 60_000L, "Cooldown bypass attempt");

        // 6. Seed Wallet Transactions (FR-5.2, FR-1.6)
        insertTransaction(db, adanId, "CREDIT", 15, "PET Plastic Deposit", "Oak Park Bin #14", now - 2 * hour);
        insertTransaction(db, adanId, "DEBIT_REDEEM", 250, "Greenway Coffee Voucher", "Redeemed", now - 3 * day);
        insertTransaction(db, adanId, "CREDIT", 100, "River Cleanup Mission", "Admin Verified", now - 6 * day);
        insertTransaction(db, adanId, "CREDIT", 20, "Aluminum Can Deposit", "Transit Hub Bin #03", now - 1 * day);

        // 7. Rewards Marketplace (FR-9.1 to FR-9.4)
        long r1 = insertReward(db, "Zero-Waste Commuter Pass", "Metro Transit Partner", "VOUCHER",
                "50% off a weekly metro pass across Zone 1 & 2.", 450, 400, 42, 2, "Dec 31, 2026");
        insertReward(db, "Stainless Steel Refill Bottle", "EcoGoods Co-op", "ECO_PRODUCT",
                "Insulated 750ml CivicX edition refill bottle.", 900, 100, 18, 1, "Mar 31, 2027");
        insertReward(db, "Greenway Coffee Voucher", "Greenway Roasters", "VOUCHER",
                "Free artisan oat-milk latte when bringing a reusable cup.", 250, 500, 114, 4, "Dec 31, 2026");

        // Seed 1 active voucher so user can view it immediately too
        insertVoucher(db, "CX-VCH-98412", adanId, r1, "Zero-Waste Commuter Pass",
                "Metro Transit Partner", 450, "Dec 31, 2026", "ACTIVE", now - 3 * day);

        // 8. Community Causes (FR-5.4)
        insertCause(db, "Oak Park Tree Canopy Fund",
                "Every 200 CivicCoins donated plants one native sapling along the Oak Park Greenway.",
                15000, 12400, 200);

        // 9. Challenges (FR-8.1 to FR-8.3)
        long ch1 = insertChallenge(db, "Oak Park Plastic-Free Week", "Neighborhood", "Oak Park Civic Crew",
                "Recycle 15 PET items • Ends in 3 days", 15, "plastic", "AUTO_BIN", 150, "Ends in 3 days", 1);
        insertChallenge(db, "Green Canopy Tree Planting", "City-wide", "Metro Transit CSR",
                "Photo-verified sapling planting • Ends Dec 31", 1, null, "PHOTO_REVIEW", 300, "Ends Dec 31", 1);
        insertChallenge(db, "Transit Hub Recycling Sprint", "Neighborhood", "Metro Transit CSR",
                "Complete 8 verified bin deposits near Transit Hub", 8, null, "AUTO_BIN", 150, "Ends Dec 28", 1);
        insertChallenge(db, "Campus Zero-Waste Streak", "University", "Metro State Green",
                "Recycle 5 items at Campus Quad Bin #07", 5, null, "AUTO_BIN", 120, "Ends Jan 10", 1);

        // Adan already joined Challenge 1 with 11/15 progress
        ContentValues uc = new ContentValues();
        uc.put("user_id", adanId);
        uc.put("challenge_id", ch1);
        uc.put("progress_count", 11);
        uc.put("completed", 0);
        uc.put("joined_at", now - 4 * day);
        db.insert("user_challenges", null, uc);

        // 10. Cleanup Events (FR-3.3, FR-4.7)
        insertCleanupEvent(db, "EVT-RIV-209", "Weekend River Cleanup", "Oak Park Civic Crew",
                "Sat, Dec 19 • 09:00", "Riverside Trailhead", 37.77340, -122.41620, 100);

        // 11. Illegal Dumping Reports (FR-3.4, FR-3.5, FR-10.6)
        insertDumpingReport(db, "#882", adanId, "Pine St Alley", 37.77590, -122.42120,
                null, "Overflowing construction debris and plastic bags near alley entrance.", "PENDING", now - 5 * hour);

        // 12. Notifications (FR-12.1 to FR-12.4)
        insertNotification(db, adanId, "COIN_CREDIT",
                "+15 CivicCoins credited for PET Plastic at Oak Park Bin #14.", 0, now - 14 * 60_000L);
        insertNotification(db, adanId, "STREAK_RISK",
                "Streak reminder: 1 verified action today keeps your 14-day streak alive.", 0, now - 2 * hour);
        insertNotification(db, adanId, "CHALLENGE_NEW",
                "New sponsored challenge: Green Canopy Tree Planting (+300 CivicCoins).", 0, now - 1 * day);

        // 13. Admin Audit Logs (FR-10.8)
        insertAuditLog(db, "S. Patel", "DUMPING_APPROVED", "Approved Dumping Report #879 (Pine St)", now - 1 * day);
        insertAuditLog(db, "S. Patel", "BIN_CREATED", "Provisioned Oak Park Smart Bin #14 (BIN-OAK-014)", now - 12 * day);
    }

    private void insertConfig(SQLiteDatabase db, String key, String value) {
        ContentValues cv = new ContentValues();
        cv.put("config_key", key);
        cv.put("config_value", value);
        db.insert("system_config", null, cv);
    }

    private long insertUser(SQLiteDatabase db, String civicId, String name, String email, String rawPass,
                            String provider, String role, String area, String uni, String work,
                            int score, int cumCoins, int balance, int streak, String lastDate,
                            int actions, String tier, String status, long createdAt) {
        ContentValues cv = new ContentValues();
        cv.put("civic_id", civicId);
        cv.put("full_name", name);
        cv.put("email_or_phone", email);
        cv.put("password_hash", JwtSessionManager.hashPassword(rawPass));
        cv.put("auth_provider", provider);
        cv.put("role", role);
        cv.put("location_area", area);
        cv.put("university", uni);
        cv.put("workplace", work);
        cv.put("contact_info", email);
        cv.put("civic_score", score);
        cv.put("cumulative_coins", cumCoins);
        cv.put("wallet_balance", balance);
        cv.put("streak_count", streak);
        cv.put("last_action_date", lastDate);
        cv.put("verified_actions_count", actions);
        cv.put("tier", tier);
        cv.put("status", status);
        cv.put("push_enabled", 1);
        cv.put("email_enabled", 1);
        cv.put("created_at", createdAt);
        return db.insert("users", null, cv);
    }

    private void insertFriend(SQLiteDatabase db, long userId, long friendId) {
        ContentValues cv = new ContentValues();
        cv.put("user_id", userId);
        cv.put("friend_user_id", friendId);
        db.insert("friends", null, cv);
    }

    private void insertCategory(SQLiteDatabase db, String key, String name, String guidance, int coins, int min, int max) {
        ContentValues cv = new ContentValues();
        cv.put("category_key", key);
        cv.put("display_name", name);
        cv.put("bin_guidance", guidance);
        cv.put("coin_value", coins);
        cv.put("min_coin_value", min);
        cv.put("max_coin_value", max);
        db.insert("waste_categories_config", null, cv);
    }

    private long insertBin(SQLiteDatabase db, String binCode, String nfcId, String name, String type,
                           String categories, double lat, double lng, String area, int active) {
        ContentValues cv = new ContentValues();
        cv.put("bin_code", binCode);
        cv.put("nfc_tag_id", nfcId);
        cv.put("name", name);
        cv.put("bin_type", type);
        cv.put("accepted_categories", categories);
        cv.put("latitude", lat);
        cv.put("longitude", lng);
        cv.put("area", area);
        cv.put("is_active", active);
        return db.insert("civic_bins", null, cv);
    }

    private void insertVerificationEvent(SQLiteDatabase db, String eventCode, long userId, long binId,
                                         String eventType, String category, double lat, double lng,
                                         double distance, int fraudScore, String flagReason,
                                         int coins, String status, long createdAt, String notes) {
        ContentValues cv = new ContentValues();
        cv.put("event_code", eventCode);
        cv.put("user_id", userId);
        cv.put("bin_id", binId);
        cv.put("event_type", eventType);
        cv.put("waste_category", category);
        cv.put("user_lat", lat);
        cv.put("user_lng", lng);
        cv.put("distance_meters", distance);
        cv.put("fraud_score", fraudScore);
        cv.put("flag_reason", flagReason);
        cv.put("coins_awarded", coins);
        cv.put("status", status);
        cv.put("created_at", createdAt);
        cv.put("notes", notes);
        db.insert("verification_events", null, cv);
    }

    private void insertTransaction(SQLiteDatabase db, long userId, String type, int amount, String title,
                                   String source, long createdAt) {
        ContentValues cv = new ContentValues();
        cv.put("user_id", userId);
        cv.put("tx_type", type);
        cv.put("amount", amount);
        cv.put("title", title);
        cv.put("source_detail", source);
        cv.put("created_at", createdAt);
        db.insert("wallet_transactions", null, cv);
    }

    private long insertReward(SQLiteDatabase db, String title, String partner, String category, String desc,
                              int cost, int total, int remaining, int limit, String validUntil) {
        ContentValues cv = new ContentValues();
        cv.put("title", title);
        cv.put("partner_name", partner);
        cv.put("category", category);
        cv.put("description", desc);
        cv.put("coin_cost", cost);
        cv.put("inventory_total", total);
        cv.put("inventory_remaining", remaining);
        cv.put("per_user_limit", limit);
        cv.put("valid_until", validUntil);
        cv.put("is_active", 1);
        return db.insert("rewards", null, cv);
    }

    private void insertVoucher(SQLiteDatabase db, String code, long userId, long rewardId, String title,
                               String partner, int cost, String validUntil, String status, long redeemedAt) {
        ContentValues cv = new ContentValues();
        cv.put("voucher_code", code);
        cv.put("user_id", userId);
        cv.put("reward_id", rewardId);
        cv.put("reward_title", title);
        cv.put("partner_name", partner);
        cv.put("coins_deducted", cost);
        cv.put("valid_until", validUntil);
        cv.put("status", status);
        cv.put("redeemed_at", redeemedAt);
        db.insert("redemption_vouchers", null, cv);
    }

    private void insertCause(SQLiteDatabase db, String title, String desc, int goal, int raised, int unit) {
        ContentValues cv = new ContentValues();
        cv.put("title", title);
        cv.put("description", desc);
        cv.put("goal_coins", goal);
        cv.put("raised_coins", raised);
        cv.put("unit_coins", unit);
        db.insert("community_causes", null, cv);
    }

    private long insertChallenge(SQLiteDatabase db, String title, String scope, String sponsor, String desc,
                                 int target, String category, String mode, int bonus, String endsAt, int active) {
        ContentValues cv = new ContentValues();
        cv.put("title", title);
        cv.put("scope", scope);
        cv.put("sponsor_name", sponsor);
        cv.put("description", desc);
        cv.put("target_count", target);
        cv.put("target_category", category);
        cv.put("verification_mode", mode);
        cv.put("bonus_coins", bonus);
        cv.put("ends_at_label", endsAt);
        cv.put("is_active", active);
        return db.insert("challenges", null, cv);
    }

    private void insertCleanupEvent(SQLiteDatabase db, String code, String title, String host,
                                    String schedule, String location, double lat, double lng, int coins) {
        ContentValues cv = new ContentValues();
        cv.put("event_code", code);
        cv.put("title", title);
        cv.put("host_name", host);
        cv.put("schedule_label", schedule);
        cv.put("location_name", location);
        cv.put("latitude", lat);
        cv.put("longitude", lng);
        cv.put("reward_coins", coins);
        db.insert("cleanup_events", null, cv);
    }

    private void insertDumpingReport(SQLiteDatabase db, String code, long userId, String location,
                                     double lat, double lng, String photoUri, String desc, String status, long ts) {
        ContentValues cv = new ContentValues();
        cv.put("report_code", code);
        cv.put("reporter_user_id", userId);
        cv.put("location_label", location);
        cv.put("latitude", lat);
        cv.put("longitude", lng);
        cv.put("photo_uri", photoUri);
        cv.put("description", desc);
        cv.put("status", status);
        cv.put("created_at", ts);
        db.insert("dumping_reports", null, cv);
    }

    private void insertNotification(SQLiteDatabase db, long userId, String type, String msg, int read, long ts) {
        ContentValues cv = new ContentValues();
        cv.put("user_id", userId);
        cv.put("notif_type", type);
        cv.put("message", msg);
        cv.put("is_read", read);
        cv.put("created_at", ts);
        db.insert("notifications", null, cv);
    }

    private void insertAuditLog(SQLiteDatabase db, String actor, String action, String summary, long ts) {
        ContentValues cv = new ContentValues();
        cv.put("actor_name", actor);
        cv.put("action_type", action);
        cv.put("target_summary", summary);
        cv.put("created_at", ts);
        db.insert("admin_audit_logs", null, cv);
    }
}
