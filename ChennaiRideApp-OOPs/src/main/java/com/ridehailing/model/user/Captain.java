package com.ridehailing.model.user;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.Vehicle;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;

public class Captain extends User {
    private static final AtomicInteger ID_COUNTER = new AtomicInteger(2001);
    public static final Money CASH_DUES_LIMIT = Money.of(500);

    private final Vehicle vehicle;
    private CaptainStatus status;
    private final double maxPreferredTripKm;
    private Money duesOwed;
    private int offersReceived;
    private int offersAccepted;
    private LocalDateTime freeSince;
    private String currentRideId;

    /**
     * Simple constructor with default 60 km max preferred trip length.
     */
    public Captain(String name, String phone, Location location, Vehicle vehicle) {
        this(name, phone, location, vehicle, 60.0);
    }

    /**
     * Overloaded constructor specifying preferred maximum trip distance.
     */
    public Captain(String name, String phone, Location location, Vehicle vehicle, double maxPreferredTripKm) {
        this(name, phone, location, vehicle, maxPreferredTripKm, 0, 0, Money.ZERO, false);
    }

    /**
     * Full overloaded constructor for an experienced captain bringing historical ratings and opening dues.
     */
    public Captain(
            String name,
            String phone,
            Location location,
            Vehicle vehicle,
            double maxPreferredTripKm,
            int pastRatingCount,
            int pastRatingTotal,
            Money openingDues,
            boolean kycVerified) {
        super("CAP-" + ID_COUNTER.getAndIncrement(), name, phone, location, pastRatingCount, pastRatingTotal);
        if (vehicle == null) {
            throw new IllegalArgumentException("Captain must have a vehicle");
        }
        if (maxPreferredTripKm <= 0) {
            throw new IllegalArgumentException("Max preferred trip distance must be positive");
        }
        if (openingDues == null) {
            throw new IllegalArgumentException("Opening dues cannot be null");
        }
        this.vehicle = vehicle;
        this.maxPreferredTripKm = maxPreferredTripKm;
        this.duesOwed = openingDues;
        this.status = kycVerified ? CaptainStatus.OFFLINE : CaptainStatus.KYC_PENDING;
    }

    @Override
    public String getRole() {
        return "Captain";
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public CaptainStatus getStatus() {
        return status;
    }

    public double getMaxPreferredTripKm() {
        return maxPreferredTripKm;
    }

    public Money getDuesOwed() {
        return duesOwed;
    }

    public int getOffersReceived() {
        return offersReceived;
    }

    public int getOffersAccepted() {
        return offersAccepted;
    }

    public LocalDateTime getFreeSince() {
        return freeSince;
    }

    public String getCurrentRideId() {
        return currentRideId;
    }

    public void verifyKyc() {
        if (status != CaptainStatus.KYC_PENDING) {
            throw new IllegalStateException("KYC can only be verified when status is KYC_PENDING, current: " + status);
        }
        this.status = CaptainStatus.OFFLINE;
    }

    public void goOnline(Location location, LocalDateTime time) throws CaptainNotEligibleException {
        if (time == null) {
            throw new IllegalArgumentException("Time cannot be null");
        }
        if (status != CaptainStatus.OFFLINE) {
            throw new CaptainNotEligibleException(
                    "Captain " + getName() + " cannot go online from status " + status);
        }
        moveTo(location);
        this.status = CaptainStatus.AVAILABLE;
        if (this.freeSince == null || time.isAfter(this.freeSince)) {
            this.freeSince = time;
        }
    }

    public void goOffline() throws CaptainBusyException {
        if (status == CaptainStatus.ON_RIDE) {
            throw new CaptainBusyException("Captain " + getName() + " is currently on ride " + currentRideId);
        }
        if (status == CaptainStatus.KYC_PENDING) {
            throw new IllegalStateException("Captain has not completed KYC yet");
        }
        this.status = CaptainStatus.OFFLINE;
    }

    public void recordOfferReceived() {
        this.offersReceived++;
    }

    public void acceptRide(String rideId, LocalDateTime time) throws CaptainBusyException {
        if (rideId == null || rideId.isBlank()) {
            throw new IllegalArgumentException("Ride id cannot be blank");
        }
        if (status != CaptainStatus.AVAILABLE) {
            throw new CaptainBusyException("Captain " + getName() + " is not available (status: " + status + ")");
        }
        this.offersAccepted++;
        this.status = CaptainStatus.ON_RIDE;
        this.currentRideId = rideId;
    }

    public void reachPickup(Location pickup) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain must be ON_RIDE to reach pickup");
        }
        moveTo(pickup);
    }

    public void finishRide(Location dropLocation, LocalDateTime dropTime) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain must be ON_RIDE to finish a ride");
        }
        if (dropTime == null) {
            throw new IllegalArgumentException("Drop time cannot be null");
        }
        moveTo(dropLocation);
        this.status = CaptainStatus.AVAILABLE;
        this.freeSince = dropTime;
        this.currentRideId = null;
    }

    public void releaseFromCancelledRide(LocalDateTime time) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain is not ON_RIDE");
        }
        this.status = CaptainStatus.AVAILABLE;
        this.freeSince = time;
        this.currentRideId = null;
    }

    public boolean isBlockedForCash() {
        return duesOwed.isGreaterThan(CASH_DUES_LIMIT);
    }

    public void addDues(Money amount) {
        if (amount == null) {
            throw new IllegalArgumentException("Dues amount cannot be null");
        }
        this.duesOwed = this.duesOwed.plus(amount);
    }

    public Money settleDues() {
        Money settled = this.duesOwed;
        this.duesOwed = Money.ZERO;
        return settled;
    }

    public boolean isFlagged() {
        return getRatingCount() >= 5 && getAverageRating() < 4.0;
    }

    public double getAcceptanceRatePercent() {
        if (offersReceived == 0) {
            return 100.0;
        }
        return (offersAccepted * 100.0) / offersReceived;
    }
}
