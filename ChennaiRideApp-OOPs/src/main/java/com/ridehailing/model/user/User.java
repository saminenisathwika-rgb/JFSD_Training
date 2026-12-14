package com.ridehailing.model.user;

import com.ridehailing.model.common.Location;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Abstract base entity for Customers and Captains. Equality is strictly by id.
 */
public abstract class User {
    private static final Pattern PHONE_PATTERN = Pattern.compile("\\+91 \\d{5} \\d{5}");

    private final String id;
    private final String name;
    private final String phone;
    private Location location;
    private int ratingCount;
    private int ratingTotal;

    protected User(String id, String name, String phone, Location location) {
        this(id, name, phone, location, 0, 0);
    }

    protected User(String id, String name, String phone, Location location, int ratingCount, int ratingTotal) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("User id cannot be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("User name cannot be blank");
        }
        if (phone == null || !PHONE_PATTERN.matcher(phone.trim()).matches()) {
            throw new IllegalArgumentException("Phone must match '+91 98401 23456' format: " + phone);
        }
        if (location == null) {
            throw new IllegalArgumentException("Location cannot be null");
        }
        if (ratingCount < 0 || ratingTotal < 0 || (ratingCount == 0 && ratingTotal > 0)) {
            throw new IllegalArgumentException("Invalid initial rating counts");
        }
        this.id = id.trim();
        this.name = name.trim();
        this.phone = phone.trim();
        this.location = location;
        this.ratingCount = ratingCount;
        this.ratingTotal = ratingTotal;
    }

    public abstract String getRole();

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public Location getLocation() {
        return location;
    }

    public int getRatingCount() {
        return ratingCount;
    }

    public int getRatingTotal() {
        return ratingTotal;
    }

    protected final void moveTo(Location newLocation) {
        if (newLocation == null) {
            throw new IllegalArgumentException("Location cannot be null");
        }
        this.location = newLocation;
    }

    public void receiveRating(int stars) {
        if (stars < 1 || stars > 5) {
            throw new IllegalArgumentException("Rating stars must be between 1 and 5: " + stars);
        }
        this.ratingCount++;
        this.ratingTotal += stars;
    }

    public double getAverageRating() {
        if (ratingCount == 0) {
            return 0.0;
        }
        return (double) ratingTotal / ratingCount;
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof User other)) {
            return false;
        }
        return this.id.equals(other.id);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("%s (%s, %s, avg=%.2f)", name, id, getRole(), getAverageRating());
    }
}
