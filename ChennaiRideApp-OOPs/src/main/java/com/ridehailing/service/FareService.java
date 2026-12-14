package com.ridehailing.service;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.model.vehicle.Vehicle;
import com.ridehailing.model.vehicle.VehicleType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class FareService {
    public static final int FREE_WAITING_MINUTES = 3;
    public static final Money WAITING_FEE_PER_MINUTE = Money.of(1);
    public static final int NIGHT_CHARGE_PERCENT = 20;
    public static final String COUPON_FIRSTRIDE = "FIRSTRIDE";
    public static final Money FIRSTRIDE_MIN_TRIP = Money.of(100);
    public static final Money FIRSTRIDE_DISCOUNT = Money.of(50);

    private static final List<Vehicle> PROTOTYPE_VEHICLES = List.of(
            new Bike("TN-00-AA-0001", "Prototype Bike"),
            new Auto("TN-00-AA-0002", "Prototype Auto"),
            new CabEconomy("TN-00-AA-0003", "Prototype Sedan"),
            new CabPremium("TN-00-AA-0004", "Prototype SUV")
    );

    public double calculateSurge(
            Location pickup,
            VehicleType vehicleType,
            LocalDateTime now,
            int openRequestsNearPickup,
            int freeCaptainsNearPickup) {
        double surge = 1.0;
        if (ServiceArea.isPeakHour(now)) {
            surge += 0.1;
            if (ServiceArea.isHotspot(pickup)) {
                surge += 0.3;
            }
        }
        int demand = openRequestsNearPickup + 1;
        int supply = Math.max(0, freeCaptainsNearPickup);
        if (supply == 0) {
            surge += 0.5;
        } else if (demand > supply) {
            surge += 0.25 * (demand - supply) / (double) supply;
        }
        double rounded = BigDecimal.valueOf(surge)
                .setScale(1, RoundingMode.HALF_UP)
                .doubleValue();
        return Math.min(2.0, rounded);
    }

    public Vehicle prototypeFor(VehicleType type) {
        for (Vehicle v : PROTOTYPE_VEHICLES) {
            if (v.getType() == type) {
                return v;
            }
        }
        throw new IllegalArgumentException("Unsupported vehicle type: " + type);
    }

    public FareEstimate estimateFare(
            VehicleType type,
            Location pickup,
            Location drop,
            LocalDateTime now,
            int openRequestsNearPickup,
            int freeCaptainsNearPickup) {
        Vehicle vehicle = prototypeFor(type);
        double distanceKm = pickup.distanceTo(drop);
        boolean peak = ServiceArea.isPeakHour(now);
        boolean congested = ServiceArea.isCongestedZone(pickup) || ServiceArea.isCongestedZone(drop);
        long minutes = vehicle.travelMinutes(distanceKm, peak, congested);
        double surge = calculateSurge(pickup, type, now, openRequestsNearPickup, freeCaptainsNearPickup);

        Money baseFare = vehicle.calculateBaseFare(distanceKm, minutes);
        Money surgeCharge = baseFare.times(BigDecimal.valueOf(surge).subtract(BigDecimal.ONE));
        Money subtotal = baseFare.plus(surgeCharge);
        Money gst = subtotal.percent(FareReceipt.GST_PERCENT);
        Money total = subtotal.plus(gst);
        return new FareEstimate(type, distanceKm, minutes, surge, baseFare, surgeCharge, gst, total);
    }

    public List<FareEstimate> estimateAllVehicles(
            Location pickup,
            Location drop,
            LocalDateTime now,
            int openRequestsNearPickup,
            CaptainService captainService) {
        List<FareEstimate> estimates = new ArrayList<>();
        for (VehicleType type : VehicleType.values()) {
            int freeSupply = captainService.countFreeCaptainsNear(pickup, type, MatchingService.MATCH_RADIUS_KM);
            estimates.add(estimateFare(type, pickup, drop, now, openRequestsNearPickup, freeSupply));
        }
        return estimates;
    }

    public FareReceipt buildReceipt(
            String rideId,
            Vehicle vehicle,
            double distanceKm,
            long durationMinutes,
            double surgeMultiplier,
            long waitingMinutes,
            LocalDateTime startedAt,
            String couponCode,
            List<OutstandingFee> previousFees) {
        Money baseFare = vehicle.calculateBaseFare(distanceKm, durationMinutes);

        long billableWait = Math.max(0L, waitingMinutes - FREE_WAITING_MINUTES);
        Money waitingCharge = WAITING_FEE_PER_MINUTE.times(billableWait);

        BigDecimal surgeDelta = BigDecimal.valueOf(surgeMultiplier).subtract(BigDecimal.ONE);
        Money surgeCharge = surgeDelta.compareTo(BigDecimal.ZERO) > 0
                ? baseFare.times(surgeDelta)
                : Money.ZERO;

        Money nightCharge = ServiceArea.isNightHour(startedAt)
                ? baseFare.plus(surgeCharge).percent(NIGHT_CHARGE_PERCENT)
                : Money.ZERO;

        Money tripFare = baseFare.plus(waitingCharge).plus(surgeCharge).plus(nightCharge);

        Money couponDiscount = Money.ZERO;
        String normalizedCoupon = couponCode == null ? null : couponCode.trim().toUpperCase();
        if (COUPON_FIRSTRIDE.equals(normalizedCoupon) && !tripFare.isLessThan(FIRSTRIDE_MIN_TRIP)) {
            Money maxAllowedDiscount = tripFare.isGreaterThan(vehicle.minimumFare())
                    ? tripFare.minus(vehicle.minimumFare())
                    : Money.ZERO;
            couponDiscount = FIRSTRIDE_DISCOUNT.min(maxAllowedDiscount);
        }

        return new FareReceipt(
                rideId,
                vehicle.getType(),
                distanceKm,
                durationMinutes,
                surgeMultiplier,
                waitingMinutes,
                baseFare,
                waitingCharge,
                surgeCharge,
                nightCharge,
                normalizedCoupon,
                couponDiscount,
                previousFees
        );
    }
}
