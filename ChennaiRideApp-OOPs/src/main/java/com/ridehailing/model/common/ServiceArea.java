package com.ridehailing.model.common;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Defines Chennai Metro service boundaries, hotspots, congested zones, and peak/night windows.
 */
public final class ServiceArea {
    public static final double MIN_LAT = 12.80;
    public static final double MAX_LAT = 13.20;
    public static final double MIN_LON = 80.00;
    public static final double MAX_LON = 80.32;

    public static final double HOTSPOT_RADIUS_KM = 1.5;
    public static final double CONGESTED_RADIUS_KM = 3.0;

    private static final List<Location> HOTSPOTS = List.of(
            ChennaiPlaces.CHENNAI_CENTRAL,
            ChennaiPlaces.KOYAMBEDU,
            ChennaiPlaces.CHENNAI_AIRPORT
    );

    private static final List<Location> CONGESTED_ZONES = List.of(
            ChennaiPlaces.T_NAGAR,
            ChennaiPlaces.KOYAMBEDU,
            ChennaiPlaces.PERUNGUDI,
            ChennaiPlaces.SHOLINGANALLUR
    );

    private ServiceArea() {
    }

    public static boolean isInside(Location location) {
        if (location == null) {
            throw new IllegalArgumentException("Location cannot be null");
        }
        double lat = location.getLatitude();
        double lon = location.getLongitude();
        return lat >= MIN_LAT && lat <= MAX_LAT && lon >= MIN_LON && lon <= MAX_LON;
    }

    public static boolean isHotspot(Location location) {
        if (location == null) {
            throw new IllegalArgumentException("Location cannot be null");
        }
        return HOTSPOTS.stream().anyMatch(h -> h.isWithinKm(location, HOTSPOT_RADIUS_KM));
    }

    public static boolean isCongestedZone(Location location) {
        if (location == null) {
            throw new IllegalArgumentException("Location cannot be null");
        }
        return CONGESTED_ZONES.stream().anyMatch(z -> z.isWithinKm(location, CONGESTED_RADIUS_KM));
    }

    public static boolean isPeakHour(LocalDateTime time) {
        if (time == null) {
            throw new IllegalArgumentException("Time cannot be null");
        }
        int hour = time.getHour();
        return (hour >= 8 && hour < 11) || (hour >= 17 && hour < 21);
    }

    public static boolean isNightHour(LocalDateTime time) {
        if (time == null) {
            throw new IllegalArgumentException("Time cannot be null");
        }
        int hour = time.getHour();
        return hour >= 23 || hour < 5;
    }
}
