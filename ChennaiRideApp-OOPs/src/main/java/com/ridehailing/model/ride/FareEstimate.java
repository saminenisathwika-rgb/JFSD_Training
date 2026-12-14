package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.VehicleType;

import java.util.Objects;

public final class FareEstimate {
    private final VehicleType vehicleType;
    private final double distanceKm;
    private final long estimatedMinutes;
    private final double surgeMultiplier;
    private final Money baseFare;
    private final Money surgeCharge;
    private final Money gst;
    private final Money total;

    public FareEstimate(
            VehicleType vehicleType,
            double distanceKm,
            long estimatedMinutes,
            double surgeMultiplier,
            Money baseFare,
            Money surgeCharge,
            Money gst,
            Money total) {
        this.vehicleType = Objects.requireNonNull(vehicleType);
        this.distanceKm = distanceKm;
        this.estimatedMinutes = estimatedMinutes;
        this.surgeMultiplier = surgeMultiplier;
        this.baseFare = Objects.requireNonNull(baseFare);
        this.surgeCharge = Objects.requireNonNull(surgeCharge);
        this.gst = Objects.requireNonNull(gst);
        this.total = Objects.requireNonNull(total);
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public long getEstimatedMinutes() {
        return estimatedMinutes;
    }

    public double getSurgeMultiplier() {
        return surgeMultiplier;
    }

    public Money getBaseFare() {
        return baseFare;
    }

    public Money getSurgeCharge() {
        return surgeCharge;
    }

    public Money getGst() {
        return gst;
    }

    public Money getTotal() {
        return total;
    }

    @Override
    public String toString() {
        return String.format("%-12s | %5.2f km | %2d min | Surge %.1fx | Total %s (incl. GST %s)",
                vehicleType.getDisplayName(), distanceKm, estimatedMinutes, surgeMultiplier, total, gst);
    }
}
