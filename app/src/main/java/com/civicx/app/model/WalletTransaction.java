package com.civicx.app.model;

public class WalletTransaction {
    public long id;
    public long userId;
    public String txType; // CREDIT, DEBIT_REDEEM, DEBIT_DONATE
    public int amount;
    public String title;
    public String sourceDetail;
    public long createdAt;
}
