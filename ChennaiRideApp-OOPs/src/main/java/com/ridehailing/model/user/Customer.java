package com.ridehailing.model.user;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public class Customer extends User {
    private static final AtomicInteger ID_COUNTER = new AtomicInteger(1001);
    private static final Money MAX_TOP_UP = Money.of(10000);

    private final String upiId;
    private Money walletBalance;
    private final List<Ride> rideHistory = new ArrayList<>();
    private final List<OutstandingFee> outstandingFees = new ArrayList<>();
    private final Set<String> usedCoupons = new HashSet<>();

    public Customer(String name, String phone, Location location, String upiId) {
        this(name, phone, location, upiId, Money.ZERO);
    }

    public Customer(String name, String phone, Location location, String upiId, Money initialWallet) {
        super("CUS-" + ID_COUNTER.getAndIncrement(), name, phone, location);
        if (upiId == null || !upiId.contains("@")) {
            throw new IllegalArgumentException("UPI ID must contain '@': " + upiId);
        }
        if (initialWallet == null) {
            throw new IllegalArgumentException("Initial wallet balance cannot be null");
        }
        this.upiId = upiId.trim();
        this.walletBalance = initialWallet;
    }

    @Override
    public String getRole() {
        return "Customer";
    }

    public String getUpiId() {
        return upiId;
    }

    public Money getWalletBalance() {
        return walletBalance;
    }

    public void updateLocation(Location newLocation) {
        moveTo(newLocation);
    }

    public void topUpWallet(Money amount) {
        if (amount == null || amount.isZero()) {
            throw new IllegalArgumentException("Top-up amount must be positive");
        }
        if (amount.isGreaterThan(MAX_TOP_UP)) {
            throw new IllegalArgumentException("Top-up cannot exceed " + MAX_TOP_UP + " per transaction");
        }
        this.walletBalance = this.walletBalance.plus(amount);
    }

    public void debitWallet(Money amount) throws InsufficientWalletBalanceException {
        if (amount == null) {
            throw new IllegalArgumentException("Debit amount cannot be null");
        }
        if (this.walletBalance.isLessThan(amount)) {
            throw new InsufficientWalletBalanceException(this.walletBalance, amount);
        }
        this.walletBalance = this.walletBalance.minus(amount);
    }

    public List<Ride> getRideHistory() {
        return Collections.unmodifiableList(rideHistory);
    }

    public void addRideToHistory(Ride ride) {
        if (ride == null) {
            throw new IllegalArgumentException("Ride cannot be null");
        }
        if (!rideHistory.contains(ride)) {
            rideHistory.add(ride);
        }
    }

    public void addOutstandingFee(OutstandingFee fee) {
        if (fee == null) {
            throw new IllegalArgumentException("Outstanding fee cannot be null");
        }
        outstandingFees.add(fee);
    }

    public List<OutstandingFee> getOutstandingFees() {
        return Collections.unmodifiableList(outstandingFees);
    }

    public Money getTotalOutstandingFees() {
        Money sum = Money.ZERO;
        for (OutstandingFee fee : outstandingFees) {
            sum = sum.plus(fee.getAmount());
        }
        return sum;
    }

    public List<OutstandingFee> consumeOutstandingFees() {
        List<OutstandingFee> snapshot = new ArrayList<>(outstandingFees);
        outstandingFees.clear();
        return Collections.unmodifiableList(snapshot);
    }

    public boolean hasUsedCoupon(String couponCode) {
        if (couponCode == null || couponCode.isBlank()) {
            return false;
        }
        return usedCoupons.contains(couponCode.trim().toUpperCase());
    }

    public void markCouponUsed(String couponCode) {
        if (couponCode == null || couponCode.isBlank()) {
            throw new IllegalArgumentException("Coupon code cannot be blank");
        }
        usedCoupons.add(couponCode.trim().toUpperCase());
    }

    public Set<String> getUsedCoupons() {
        return Collections.unmodifiableSet(usedCoupons);
    }
}
