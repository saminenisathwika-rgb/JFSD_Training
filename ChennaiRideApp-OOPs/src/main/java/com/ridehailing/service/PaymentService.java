package com.ridehailing.service;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Customer;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.time.SimulatedClock;

import java.util.List;
import java.util.Objects;

/**
 * Processes payments via dynamic dispatch on Payable without instanceof checks.
 */
public class PaymentService {
    private final SimulatedClock clock;
    private final EarningsService earningsService;
    private final List<Notifier> notifiers;

    public PaymentService(SimulatedClock clock, EarningsService earningsService, List<Notifier> notifiers) {
        this.clock = Objects.requireNonNull(clock, "Clock cannot be null");
        this.earningsService = Objects.requireNonNull(earningsService, "EarningsService cannot be null");
        this.notifiers = Objects.requireNonNull(notifiers, "Notifiers cannot be null");
    }

    public PaymentStatus processPayment(Ride ride, Payable payable) throws RideHailingException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        Objects.requireNonNull(payable, "Payable cannot be null");

        if (ride.getStatus() != RideStatus.IN_PROGRESS && ride.getStatus() != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException(
                    "Cannot process payment for ride " + ride.getId() + " in status " + ride.getStatus());
        }
        FareReceipt receipt = ride.getReceipt();
        if (receipt == null) {
            throw new IllegalStateException("Receipt must be built before processing payment");
        }

        try {
            PaymentStatus result = payable.pay(receipt.getTotal());
            if (result == PaymentStatus.SUCCESS) {
                ride.complete(payable.method(), clock.now());
                Customer customer = ride.getRequest().getCustomer();
                if (!receipt.getAppliedFees().isEmpty()) {
                    customer.consumeOutstandingFees();
                }
                if (receipt.getCouponCode() != null && !receipt.getCouponDiscount().isZero()) {
                    customer.markCouponUsed(receipt.getCouponCode());
                }
                earningsService.recordRideSettlement(ride, payable.method());
                dispatchNotifications(customer, RideEvent.PAYMENT_SUCCESS,
                        "Paid " + receipt.getTotal() + " via " + payable.method() + " for " + ride.getId());
                dispatchNotifications(customer, RideEvent.RIDE_COMPLETED,
                        "Ride " + ride.getId() + " completed. Thank you for riding!");
                dispatchNotifications(ride.getCaptain(), RideEvent.RIDE_COMPLETED,
                        "Ride " + ride.getId() + " completed and settled via " + payable.method());
                return PaymentStatus.SUCCESS;
            }
            ride.markPaymentPending(clock.now(), "Payment failed: " + payable.resultMessage());
            dispatchNotifications(ride.getRequest().getCustomer(), RideEvent.PAYMENT_FAILED,
                    "Payment failed for " + ride.getId() + ": " + payable.resultMessage());
            return PaymentStatus.FAILED;
        } catch (InsufficientWalletBalanceException ex) {
            ride.markPaymentPending(clock.now(), "Payment failed: " + ex.getMessage());
            dispatchNotifications(ride.getRequest().getCustomer(), RideEvent.PAYMENT_FAILED,
                    "Wallet payment failed for " + ride.getId() + ": " + ex.getMessage());
            throw ex;
        }
    }

    private void dispatchNotifications(com.ridehailing.model.user.User user, RideEvent event, String message) {
        for (Notifier notifier : notifiers) {
            if (notifier.handles(event)) {
                notifier.notify(user, event, message);
            }
        }
    }
}
