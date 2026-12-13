package com.civicx.app.model;

public class VerificationEvent {
    public long id;
    public String eventCode;
    public long userId;
    public String userCivicId;
    public long scanId;
    public long binId;
    public String binName;
    public long challengeId;
    public String eventType; // BIN_QR, BIN_NFC, CLEANUP_EVENT, GREEN_CHALLENGE_PHOTO
    public String wasteCategory;
    public double userLat;
    public double userLng;
    public double distanceMeters;
    public int fraudScore;
    public String flagReason;
    public int coinsAwarded;
    public String photoUri;
    public String notes;
    public String status; // APPROVED, REJECTED, FLAGGED, PENDING
    public long createdAt;
}
