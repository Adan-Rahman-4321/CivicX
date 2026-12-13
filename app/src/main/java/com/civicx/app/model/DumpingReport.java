package com.civicx.app.model;

public class DumpingReport {
    public long id;
    public String reportCode;
    public long reporterUserId;
    public String reporterCivicId;
    public String reporterName;
    public String locationLabel;
    public double latitude;
    public double longitude;
    public String photoUri;
    public String description;
    public String status; // PENDING, APPROVED, ESCALATED, REJECTED
    public long createdAt;
}
