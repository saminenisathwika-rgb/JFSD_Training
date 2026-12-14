package com.ridehailing.model.vehicle;

import com.ridehailing.model.common.Money;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Abstract base class for all vehicles operating in Chennai.
 */
public abstract class Vehicle {
    private static final Pattern TN_PLATE_PATTERN = Pattern.compile("TN-\\d{2}-[A-Z]{1,2}-\\d{4}");

    private final String registrationNumber;
    private final String model;
    private final String colour;

    protected Vehicle(String registrationNumber, String model) {
        this(registrationNumber, model, "White");
    }

    protected Vehicle(String registrationNumber, String model, String colour) {
        if (registrationNumber == null || !TN_PLATE_PATTERN.matcher(registrationNumber.trim()).matches()) {
            throw new IllegalArgumentException(
                    "Invalid Tamil Nadu registration plate (expected TN-XX-AB-1234): " + registrationNumber);
        }
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("Vehicle model cannot be blank");
        }
        if (colour == null || colour.isBlank()) {
            throw new IllegalArgumentException("Vehicle colour cannot be blank");
        }
        this.registrationNumber = registrationNumber.trim();
        this.model = model.trim();
        this.colour = colour.trim();
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public String getModel() {
        return model;
    }

    public String getColour() {
        return colour;
    }

    public abstract VehicleType getType();

    public abstract Money baseFare();

    public abstract Money perKmRate();

    public abstract Money perMinuteRate();

    public abstract Money minimumFare();

    public abstract int seatCapacity();

    public abstract double averageSpeedKmph();

    public abstract double peakSpeedKmph();

    /**
     * Polymorphic template method computing base fare from overridden rate methods.
     */
    public final Money calculateBaseFare(double distanceKm, long minutes) {
        if (distanceKm < 0 || minutes < 0) {
            throw new IllegalArgumentException("Distance and minutes cannot be negative");
        }
        BigDecimal distCost = perKmRate().asBigDecimal().multiply(BigDecimal.valueOf(distanceKm));
        BigDecimal timeCost = perMinuteRate().asBigDecimal().multiply(BigDecimal.valueOf(minutes));
        Money total = baseFare().plus(Money.of(distCost)).plus(Money.of(timeCost));
        return total.max(minimumFare());
    }

    public long travelMinutes(double distanceKm, boolean peakHour, boolean congestedZone) {
        if (distanceKm < 0) {
            throw new IllegalArgumentException("Distance cannot be negative");
        }
        double speed = peakHour ? peakSpeedKmph() : averageSpeedKmph();
        if (peakHour && congestedZone) {
            speed *= 0.60;
        }
        long minutes = (long) Math.ceil((distanceKm / speed) * 60.0);
        return Math.max(1L, minutes);
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Vehicle other)) {
            return false;
        }
        return this.registrationNumber.equals(other.registrationNumber);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(registrationNumber);
    }

    @Override
    public String toString() {
        return String.format("%s [%s, %s, %s]", getType().getDisplayName(), registrationNumber, model, colour);
    }
}
