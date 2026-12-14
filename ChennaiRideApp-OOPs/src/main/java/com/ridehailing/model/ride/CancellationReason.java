package com.ridehailing.model.ride;

public enum CancellationReason {
    CUSTOMER_CHANGED_PLANS(Party.CUSTOMER, "Customer changed plans"),
    CUSTOMER_NO_SHOW(Party.CAPTAIN, "Customer no-show at pickup"),
    OTP_FAILED(Party.SYSTEM, "3 consecutive wrong OTP attempts"),
    NO_CAPTAIN_AVAILABLE(Party.SYSTEM, "No eligible captain available");

    public enum Party {
        CUSTOMER,
        CAPTAIN,
        SYSTEM
    }

    private final Party allowedParty;
    private final String description;

    CancellationReason(Party allowedParty, String description) {
        this.allowedParty = allowedParty;
        this.description = description;
    }

    public Party getAllowedParty() {
        return allowedParty;
    }

    public String getDescription() {
        return description;
    }
}
