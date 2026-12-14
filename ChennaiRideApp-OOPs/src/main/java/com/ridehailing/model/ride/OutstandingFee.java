package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;

import java.time.LocalDateTime;
import java.util.Objects;

public final class OutstandingFee {
    private final String rideId;
    private final Captain owedToCaptain;
    private final Money amount;
    private final CancellationReason reason;
    private final LocalDateTime incurredAt;

    public OutstandingFee(
            String rideId,
            Captain owedToCaptain,
            Money amount,
            CancellationReason reason,
            LocalDateTime incurredAt) {
        this.rideId = Objects.requireNonNull(rideId, "Ride id cannot be null");
        this.owedToCaptain = Objects.requireNonNull(owedToCaptain, "Owed captain cannot be null");
        this.amount = Objects.requireNonNull(amount, "Amount cannot be null");
        this.reason = Objects.requireNonNull(reason, "Reason cannot be null");
        this.incurredAt = Objects.requireNonNull(incurredAt, "Incurred time cannot be null");
    }

    public String getRideId() {
        return rideId;
    }

    public Captain getOwedToCaptain() {
        return owedToCaptain;
    }

    public Money getAmount() {
        return amount;
    }

    public CancellationReason getReason() {
        return reason;
    }

    public LocalDateTime getIncurredAt() {
        return incurredAt;
    }

    @Override
    public String toString() {
        return String.format("%s (%s -> %s, %s)", amount, reason.name(), owedToCaptain.getName(), rideId);
    }
}
