package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;
import com.ridehailing.time.SimulatedClock;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Random;

/**
 * UPI payment that fails during a configured bank outage window and otherwise generates a seeded 12-digit reference.
 * Overrides pay() with fewer checked exceptions than Payable.
 */
public class UpiPayment implements Payable {
    private final String upiId;
    private final SimulatedClock clock;
    private final LocalDateTime outageStart;
    private final LocalDateTime outageEnd;
    private final Random random;

    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String message = "Not attempted";
    private String transactionReference;

    public UpiPayment(String upiId, SimulatedClock clock, Random random) {
        this(upiId, clock, random, null, null);
    }

    public UpiPayment(
            String upiId,
            SimulatedClock clock,
            Random random,
            LocalDateTime outageStart,
            LocalDateTime outageEnd) {
        if (upiId == null || !upiId.contains("@")) {
            throw new IllegalArgumentException("Invalid UPI ID: " + upiId);
        }
        this.upiId = upiId;
        this.clock = Objects.requireNonNull(clock, "Clock cannot be null");
        this.random = Objects.requireNonNull(random, "Random cannot be null");
        this.outageStart = outageStart;
        this.outageEnd = outageEnd;
    }

    @Override
    public PaymentStatus pay(Money amount) {
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("UPI payment already attempted");
        }
        if (amount == null) {
            throw new IllegalArgumentException("Payment amount cannot be null");
        }
        LocalDateTime now = clock.now();
        boolean inOutage = outageStart != null && outageEnd != null
                && !now.isBefore(outageStart) && !now.isAfter(outageEnd);
        if (inOutage) {
            this.status = PaymentStatus.FAILED;
            this.message = "UPI bank gateway outage for " + upiId + " at " + now;
            return this.status;
        }
        long refNum = 100_000_000_000L + (Math.abs(random.nextLong()) % 900_000_000_000L);
        this.transactionReference = String.valueOf(refNum);
        this.status = PaymentStatus.SUCCESS;
        this.message = "UPI paid " + amount + " via " + upiId + " (Ref: " + transactionReference + ")";
        return this.status;
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.UPI;
    }

    @Override
    public PaymentStatus status() {
        return status;
    }

    @Override
    public String resultMessage() {
        return message;
    }

    public String getTransactionReference() {
        return transactionReference;
    }
}
