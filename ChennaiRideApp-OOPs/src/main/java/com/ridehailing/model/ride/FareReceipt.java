package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.VehicleType;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable itemised receipt that computes tripFare, subtotal, GST (5%), and total from its line items.
 */
public final class FareReceipt {
    public static final int GST_PERCENT = 5;

    private final String rideId;
    private final VehicleType vehicleType;
    private final double distanceKm;
    private final long durationMinutes;
    private final double surgeMultiplier;
    private final long waitingMinutes;
    private final Money baseFare;
    private final Money waitingCharge;
    private final Money surgeCharge;
    private final Money nightCharge;
    private final Money tripFare;
    private final String couponCode;
    private final Money couponDiscount;
    private final List<OutstandingFee> appliedFees;
    private final Money previousFees;
    private final Money subtotal;
    private final Money gst;
    private final Money total;

    public FareReceipt(
            String rideId,
            VehicleType vehicleType,
            double distanceKm,
            long durationMinutes,
            double surgeMultiplier,
            long waitingMinutes,
            Money baseFare,
            Money waitingCharge,
            Money surgeCharge,
            Money nightCharge,
            String couponCode,
            Money couponDiscount,
            List<OutstandingFee> appliedFees) {
        this.rideId = Objects.requireNonNull(rideId, "Ride id cannot be null");
        this.vehicleType = Objects.requireNonNull(vehicleType, "Vehicle type cannot be null");
        this.distanceKm = distanceKm;
        this.durationMinutes = durationMinutes;
        this.surgeMultiplier = surgeMultiplier;
        this.waitingMinutes = waitingMinutes;
        this.baseFare = Objects.requireNonNull(baseFare, "Base fare cannot be null");
        this.waitingCharge = Objects.requireNonNull(waitingCharge, "Waiting charge cannot be null");
        this.surgeCharge = Objects.requireNonNull(surgeCharge, "Surge charge cannot be null");
        this.nightCharge = Objects.requireNonNull(nightCharge, "Night charge cannot be null");
        this.couponCode = couponCode;
        this.couponDiscount = Objects.requireNonNull(couponDiscount, "Coupon discount cannot be null");
        this.appliedFees = appliedFees == null ? List.of() : List.copyOf(appliedFees);

        Money feeSum = Money.ZERO;
        for (OutstandingFee fee : this.appliedFees) {
            feeSum = feeSum.plus(fee.getAmount());
        }
        this.previousFees = feeSum;
        this.tripFare = baseFare.plus(waitingCharge).plus(surgeCharge).plus(nightCharge);
        this.subtotal = tripFare.minus(couponDiscount).plus(previousFees);
        this.gst = subtotal.percent(GST_PERCENT);
        this.total = subtotal.plus(gst);
    }

    public String getRideId() {
        return rideId;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public long getDurationMinutes() {
        return durationMinutes;
    }

    public double getSurgeMultiplier() {
        return surgeMultiplier;
    }

    public long getWaitingMinutes() {
        return waitingMinutes;
    }

    public Money getBaseFare() {
        return baseFare;
    }

    public Money getWaitingCharge() {
        return waitingCharge;
    }

    public Money getSurgeCharge() {
        return surgeCharge;
    }

    public Money getNightCharge() {
        return nightCharge;
    }

    public Money getTripFare() {
        return tripFare;
    }

    public String getCouponCode() {
        return couponCode;
    }

    public Money getCouponDiscount() {
        return couponDiscount;
    }

    public List<OutstandingFee> getAppliedFees() {
        return Collections.unmodifiableList(appliedFees);
    }

    public Money getPreviousFees() {
        return previousFees;
    }

    public Money getSubtotal() {
        return subtotal;
    }

    public Money getGst() {
        return gst;
    }

    public Money getTotal() {
        return total;
    }

    public String formatText() {
        StringBuilder sb = new StringBuilder();
        sb.append("  --- Fare Receipt (").append(rideId).append(" / ").append(vehicleType.getDisplayName()).append(") ---\n");
        sb.append(String.format("  Distance / Duration : %.2f km, %d min (Surge %.1fx)\n", distanceKm, durationMinutes, surgeMultiplier));
        sb.append(String.format("  Fare before surge   : %s\n", baseFare));
        if (!waitingCharge.isZero()) {
            sb.append(String.format("  Waiting (%d min)     : %s\n", waitingMinutes, waitingCharge));
        }
        if (!surgeCharge.isZero()) {
            sb.append(String.format("  Surge charge        : %s\n", surgeCharge));
        }
        if (!nightCharge.isZero()) {
            sb.append(String.format("  Night charge (20%%)  : %s\n", nightCharge));
        }
        sb.append(String.format("  Trip fare           : %s\n", tripFare));
        if (!couponDiscount.isZero()) {
            sb.append(String.format("  Coupon (%-9s)  : - %s\n", couponCode, couponDiscount));
        }
        if (!previousFees.isZero()) {
            sb.append(String.format("  Previous fees       : %s\n", previousFees));
        }
        sb.append(String.format("  Subtotal            : %s\n", subtotal));
        sb.append(String.format("  GST (5%%)            : %s\n", gst));
        sb.append(String.format("  TOTAL               : %s\n", total));
        return sb.toString();
    }

    @Override
    public String toString() {
        return formatText();
    }
}
