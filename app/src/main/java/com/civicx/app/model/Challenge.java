package com.civicx.app.model;

public class Challenge {
    public long id;
    public String title;
    public String scope; // Personal, Neighborhood, University, City-wide
    public String sponsorName;
    public String description;
    public int targetCount;
    public String targetCategory; // nullable
    public String verificationMode; // AUTO_BIN, EVENT_CHECKIN, PHOTO_REVIEW
    public int bonusCoins;
    public String endsAtLabel;
    public boolean isActive;
    // User join state
    public boolean joined;
    public int progressCount;
    public boolean completed;
    public int participantsCount;
}
