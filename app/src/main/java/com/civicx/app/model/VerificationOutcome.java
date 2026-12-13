package com.civicx.app.model;

public class VerificationOutcome {
    public enum Status {
        APPROVED,
        FLAGGED_FOR_REVIEW,
        REJECTED_PROXIMITY,
        REJECTED_COOLDOWN,
        REJECTED_DAILY_CAP,
        REJECTED_ACCOUNT_BLOCKED,
        REJECTED_INVALID_BIN,
        PENDING_PARTNER_REVIEW
    }

    public Status status;
    public String eventCode;
    public String message;
    public int coinsCredited;
    public double distanceMeters;
    public long cooldownRemainingMinutes;
    public int actionsUsedToday;
    public int dailyCap;
    public boolean tierUpgraded;
    public String newTier;
    public int updatedBalance;
}
