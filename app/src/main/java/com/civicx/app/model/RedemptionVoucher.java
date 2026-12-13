package com.civicx.app.model;

public class RedemptionVoucher {
    public long id;
    public String voucherCode;
    public long userId;
    public long rewardId;
    public String rewardTitle;
    public String partnerName;
    public int coinsDeducted;
    public String validUntil;
    public String status; // ACTIVE, USED
    public long redeemedAt;
}
