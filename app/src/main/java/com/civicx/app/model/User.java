package com.civicx.app.model;

public class User {
    public long id;
    public String civicId;
    public String fullName;
    public String emailOrPhone;
    public String authProvider;
    public String role; // CITIZEN, ADMIN, PARTNER
    public String locationArea;
    public String university;
    public String workplace;
    public String contactInfo;
    public String avatarUri;
    public int civicScore;
    public int cumulativeCoins;
    public int walletBalance;
    public int streakCount;
    public String lastActionDate;
    public int verifiedActionsCount;
    public String tier; // Bronze, Silver, Gold, Diamond
    public String status; // ACTIVE, SUSPENDED, BANNED
    public boolean pushEnabled;
    public boolean emailEnabled;
    public long createdAt;
    public String firebaseUid; // Firebase Auth UID — links Firebase identity to this local record

    public static String computeTier(int cumulativeCoins) {
        if (cumulativeCoins >= 20000) return "Diamond";
        if (cumulativeCoins >= 5000) return "Gold";
        if (cumulativeCoins >= 1000) return "Silver";
        return "Bronze";
    }

    public int coinsToNextTier() {
        if (cumulativeCoins < 1000) return 1000 - cumulativeCoins;
        if (cumulativeCoins < 5000) return 5000 - cumulativeCoins;
        if (cumulativeCoins < 20000) return 20000 - cumulativeCoins;
        return 0;
    }

    public String nextTierName() {
        if (cumulativeCoins < 1000) return "Silver Tier";
        if (cumulativeCoins < 5000) return "Gold Tier";
        if (cumulativeCoins < 20000) return "Diamond Tier";
        return "Max Tier";
    }
}
