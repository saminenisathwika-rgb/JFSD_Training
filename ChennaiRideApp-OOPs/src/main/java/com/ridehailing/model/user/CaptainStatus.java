package com.ridehailing.model.user;

public enum CaptainStatus {
    KYC_PENDING(false),
    OFFLINE(false),
    AVAILABLE(true),
    ON_RIDE(false);

    private final boolean canReceiveOffers;

    CaptainStatus(boolean canReceiveOffers) {
        this.canReceiveOffers = canReceiveOffers;
    }

    public boolean canReceiveOffers() {
        return canReceiveOffers;
    }
}
