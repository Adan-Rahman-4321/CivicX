package com.civicx.app.model;

public class AuditLogEntry {
    public long id;
    public String actorName;
    public String actionType;
    public String targetSummary;
    public long createdAt;
}
