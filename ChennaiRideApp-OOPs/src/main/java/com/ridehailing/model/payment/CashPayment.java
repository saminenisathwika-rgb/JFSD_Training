package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;

/**
 * Cash payment collected directly by the captain.
 * Overrides pay() without declaring any checked exceptions.
 */
public class CashPayment implements Payable {
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String message = "Not attempted";

    @Override
    public PaymentStatus pay(Money amount) {
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("Cash payment already attempted");
        }
        if (amount == null) {
            throw new IllegalArgumentException("Payment amount cannot be null");
        }
        this.status = PaymentStatus.SUCCESS;
        this.message = "Cash collected by captain: " + amount;
        return this.status;
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.CASH;
    }

    @Override
    public PaymentStatus status() {
        return status;
    }

    @Override
    public String resultMessage() {
        return message;
    }
}
