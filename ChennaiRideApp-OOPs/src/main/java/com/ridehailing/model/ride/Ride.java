package com.ridehailing.model.ride;

import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Ride entity encapsulating state transitions. Never exposes setStatus().
 */
public class Ride {
    private static final AtomicInteger ID_COUNTER = new AtomicInteger(5001);
    private static final int MAX_OTP_ATTEMPTS = 3;

    private final String id;
    private final RideRequest request;
    private final String otp;
    private final double surgeMultiplier;
    private final FareEstimate fareEstimate;

    private RideStatus status;
    private Captain captain;
    private LocalDateTime assignedAt;
    private LocalDateTime expectedArrivalAt;
    private LocalDateTime arrivedAt;
    private LocalDateTime startedAt;
    private LocalDateTime expectedDropAt;
    private LocalDateTime completedAt;

    private Location currentDrop;
    private Location currentPosition;
    private final List<Location> routePoints = new ArrayList<>();
    private boolean destinationChanged;
    private boolean endedEarly;
    private long waitingMinutes;
    private int otpAttemptsLeft = MAX_OTP_ATTEMPTS;

    private FareReceipt receipt;
    private PaymentMethod paymentMethodUsed;
    private CancellationReason cancellationReason;
    private Money cancellationFee = Money.ZERO;

    private boolean customerRated;
    private boolean captainRated;

    private final Set<String> excludedCaptainIds = new HashSet<>();
    private final List<TimelineEntry> timeline = new ArrayList<>();

    public Ride(RideRequest request, double surgeMultiplier, FareEstimate fareEstimate, Random random) {
        this.id = "RIDE-" + ID_COUNTER.getAndIncrement();
        this.request = Objects.requireNonNull(request, "RideRequest cannot be null");
        this.surgeMultiplier = surgeMultiplier;
        this.fareEstimate = Objects.requireNonNull(fareEstimate, "FareEstimate cannot be null");
        Objects.requireNonNull(random, "Random cannot be null");
        int code = 1000 + random.nextInt(9000);
        this.otp = String.valueOf(code);

        this.status = RideStatus.REQUESTED;
        this.currentDrop = request.getDrop();
        this.currentPosition = request.getPickup();
        this.routePoints.add(request.getPickup());
        recordTimeline(request.getRequestedAt(), "Ride requested: "
                + request.getPickup().getName() + " -> " + request.getDrop().getName()
                + " (" + request.getVehicleType().getDisplayName() + ", surge " + surgeMultiplier + "x)");
    }

    private void recordTimeline(LocalDateTime at, String note) {
        timeline.add(new TimelineEntry(at, status, note));
    }

    public String getId() {
        return id;
    }

    public RideRequest getRequest() {
        return request;
    }

    public double getSurgeMultiplier() {
        return surgeMultiplier;
    }

    public FareEstimate getFareEstimate() {
        return fareEstimate;
    }

    public RideStatus getStatus() {
        return status;
    }

    public Captain getCaptain() {
        return captain;
    }

    public LocalDateTime getAssignedAt() {
        return assignedAt;
    }

    public LocalDateTime getExpectedArrivalAt() {
        return expectedArrivalAt;
    }

    public LocalDateTime getArrivedAt() {
        return arrivedAt;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getExpectedDropAt() {
        return expectedDropAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public Location getCurrentDrop() {
        return currentDrop;
    }

    public Location getCurrentPosition() {
        return currentPosition;
    }

    public boolean isDestinationChanged() {
        return destinationChanged;
    }

    public boolean isEndedEarly() {
        return endedEarly;
    }

    public long getWaitingMinutes() {
        return waitingMinutes;
    }

    public int getOtpAttemptsLeft() {
        return otpAttemptsLeft;
    }

    public FareReceipt getReceipt() {
        return receipt;
    }

    public PaymentMethod getPaymentMethodUsed() {
        return paymentMethodUsed;
    }

    public CancellationReason getCancellationReason() {
        return cancellationReason;
    }

    public Money getCancellationFee() {
        return cancellationFee;
    }

    public boolean isCustomerRated() {
        return customerRated;
    }

    public boolean isCaptainRated() {
        return captainRated;
    }

    public boolean isCaptainExcluded(String captainId) {
        return excludedCaptainIds.contains(captainId);
    }

    public void excludeCaptain(String captainId) {
        if (captainId != null) {
            excludedCaptainIds.add(captainId);
        }
    }

    public List<TimelineEntry> getTimeline() {
        return Collections.unmodifiableList(timeline);
    }

    public String revealOtpTo(Customer requester) {
        if (!request.getCustomer().equals(requester)) {
            throw new IllegalArgumentException("Only the ride's customer may view the OTP");
        }
        return otp;
    }

    public void assignCaptain(Captain captain, LocalDateTime at, LocalDateTime eta) throws InvalidRideStatusException {
        if (status != RideStatus.REQUESTED) {
            throw new InvalidRideStatusException("Cannot assign captain in status " + status);
        }
        Objects.requireNonNull(captain, "Captain cannot be null");
        Objects.requireNonNull(at, "Time cannot be null");
        Objects.requireNonNull(eta, "ETA cannot be null");
        if (captain.getVehicle().getType() != request.getVehicleType()) {
            throw new IllegalArgumentException("Captain vehicle type mismatch: expected "
                    + request.getVehicleType() + ", got " + captain.getVehicle().getType());
        }
        this.captain = captain;
        this.assignedAt = at;
        this.expectedArrivalAt = eta;
        this.status = RideStatus.CAPTAIN_ASSIGNED;
        recordTimeline(at, "Captain assigned: " + captain.getName() + " (" + captain.getVehicle().getRegistrationNumber() + "), ETA " + eta.toLocalTime());
    }

    public void reopenForMatching(Captain cancellingCaptain, LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.CAPTAIN_ASSIGNED) {
            throw new InvalidRideStatusException("Only CAPTAIN_ASSIGNED rides can reopen for matching, current: " + status);
        }
        Objects.requireNonNull(cancellingCaptain);
        excludeCaptain(cancellingCaptain.getId());
        this.captain = null;
        this.assignedAt = null;
        this.expectedArrivalAt = null;
        this.status = RideStatus.REQUESTED;
        recordTimeline(at, "Captain " + cancellingCaptain.getName() + " cancelled; ride reopened for matching");
    }

    public void markArrived(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.CAPTAIN_ASSIGNED) {
            throw new InvalidRideStatusException("Cannot mark arrived in status " + status);
        }
        Objects.requireNonNull(at, "Arrival time cannot be null");
        if (at.isBefore(expectedArrivalAt)) {
            throw new InvalidRideStatusException(
                    "Captain cannot arrive at " + at.toLocalTime() + " before ETA " + expectedArrivalAt.toLocalTime());
        }
        if (!captain.getLocation().isWithinMeters(request.getPickup(), 100.0)) {
            throw new InvalidRideStatusException("Captain must be within 100 m of pickup to mark arrived");
        }
        this.arrivedAt = at;
        this.status = RideStatus.CAPTAIN_ARRIVED;
        recordTimeline(at, "Captain arrived at pickup (" + request.getPickup().getName() + ")");
    }

    public void start(String enteredOtp, LocalDateTime at, long estimatedDurationMinutes)
            throws InvalidRideStatusException, InvalidOtpException {
        if (status != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("Ride can only start from CAPTAIN_ARRIVED, current: " + status);
        }
        Objects.requireNonNull(at, "Start time cannot be null");
        if (!this.otp.equals(enteredOtp)) {
            this.otpAttemptsLeft--;
            if (this.otpAttemptsLeft <= 0) {
                cancel(CancellationReason.OTP_FAILED, CancellationReason.Party.SYSTEM, Money.ZERO, at);
                throw new InvalidOtpException(0, "Wrong OTP entered 3 times; ride auto-cancelled with no fee");
            }
            recordTimeline(at, "Wrong OTP entered (" + otpAttemptsLeft + " attempt(s) left)");
            throw new InvalidOtpException(otpAttemptsLeft,
                    "Invalid OTP for ride " + id + ". Attempts left: " + otpAttemptsLeft);
        }
        this.waitingMinutes = Math.max(0L, Duration.between(arrivedAt, at).toMinutes());
        this.startedAt = at;
        this.expectedDropAt = at.plusMinutes(Math.max(1L, estimatedDurationMinutes));
        this.status = RideStatus.IN_PROGRESS;
        recordTimeline(at, "Trip started after OTP verification (waited " + waitingMinutes + " min)");
    }

    public void changeDestination(Location newDrop, LocalDateTime at, long remainingMinutes)
            throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Destination can only be changed while IN_PROGRESS, current: " + status);
        }
        if (destinationChanged) {
            throw new IllegalStateException("Destination can only be changed once per ride");
        }
        Objects.requireNonNull(newDrop, "New destination cannot be null");
        Objects.requireNonNull(at, "Time cannot be null");

        double fraction = progressFraction(at);
        Location midPoint = currentPosition.pointTowards(currentDrop, fraction,
                "En-route change point toward " + newDrop.getName());
        this.routePoints.add(midPoint);
        this.currentPosition = midPoint;
        this.currentDrop = newDrop;
        this.destinationChanged = true;
        this.expectedDropAt = at.plusMinutes(Math.max(1L, remainingMinutes));
        recordTimeline(at, "Destination changed mid-trip at " + midPoint.getName() + " -> new drop: " + newDrop.getName());
    }

    public void endEarly(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Ride can only end early while IN_PROGRESS, current: " + status);
        }
        Objects.requireNonNull(at, "Time cannot be null");
        double fraction = progressFraction(at);
        Location earlyStop = currentPosition.pointTowards(currentDrop, fraction,
                "Early stop (" + Math.round(fraction * 100) + "% towards " + currentDrop.getName() + ")");
        this.routePoints.add(earlyStop);
        this.currentPosition = earlyStop;
        this.currentDrop = earlyStop;
        this.endedEarly = true;
        this.expectedDropAt = at;
        recordTimeline(at, "Ride ended early at " + earlyStop.getName());
    }

    public void reachDestination(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Cannot reach destination in status " + status);
        }
        Objects.requireNonNull(at, "Time cannot be null");
        if (at.isBefore(expectedDropAt)) {
            throw new InvalidRideStatusException(
                    "Cannot complete trip at " + at.toLocalTime() + " before expected drop time " + expectedDropAt.toLocalTime());
        }
        Location lastRecorded = routePoints.get(routePoints.size() - 1);
        if (!lastRecorded.equals(currentDrop)) {
            routePoints.add(currentDrop);
        }
        this.currentPosition = currentDrop;
        recordTimeline(at, "Reached destination: " + currentDrop.getName());
    }

    public void attachReceipt(FareReceipt receipt) {
        this.receipt = Objects.requireNonNull(receipt, "Receipt cannot be null");
    }

    public void markPaymentPending(LocalDateTime at, String note) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS && status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Cannot mark payment pending from status " + status);
        }
        this.status = RideStatus.PAYMENT_PENDING;
        recordTimeline(at, note == null ? "Payment pending" : note);
    }

    public void complete(PaymentMethod method, LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS && status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Cannot complete ride from status " + status);
        }
        if (receipt == null) {
            throw new IllegalStateException("Cannot complete ride without a FareReceipt");
        }
        this.paymentMethodUsed = Objects.requireNonNull(method, "PaymentMethod cannot be null");
        this.completedAt = Objects.requireNonNull(at, "Completion time cannot be null");
        this.status = RideStatus.COMPLETED;
        recordTimeline(at, "Ride completed; paid " + receipt.getTotal() + " via " + method);
    }

    public void cancel(CancellationReason reason, CancellationReason.Party party, Money fee, LocalDateTime at)
            throws InvalidRideStatusException {
        if (!status.canBeCancelled()) {
            throw new InvalidRideStatusException("Cannot cancel ride in status " + status);
        }
        Objects.requireNonNull(reason, "Cancellation reason cannot be null");
        Objects.requireNonNull(party, "Cancelling party cannot be null");
        Objects.requireNonNull(fee, "Cancellation fee cannot be null");
        Objects.requireNonNull(at, "Cancellation time cannot be null");
        if (reason.getAllowedParty() != party) {
            throw new IllegalArgumentException(reason + " cannot be invoked by " + party);
        }
        this.cancellationReason = reason;
        this.cancellationFee = fee;
        this.status = RideStatus.CANCELLED;
        recordTimeline(at, "Cancelled (" + reason.getDescription() + ", fee " + fee + ")");
    }

    public void markCustomerRated() throws InvalidRideStatusException {
        if (status != RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Only completed rides can be rated, current: " + status);
        }
        if (customerRated) {
            throw new InvalidRideStatusException("Customer has already been rated for ride " + id);
        }
        this.customerRated = true;
    }

    public void markCaptainRated() throws InvalidRideStatusException {
        if (status != RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Only completed rides can be rated, current: " + status);
        }
        if (captainRated) {
            throw new InvalidRideStatusException("Captain has already been rated for ride " + id);
        }
        this.captainRated = true;
    }

    public double actualDistanceKm() {
        if (routePoints.size() < 2) {
            return request.getPickup().distanceTo(currentDrop);
        }
        double total = 0.0;
        for (int i = 0; i < routePoints.size() - 1; i++) {
            total += routePoints.get(i).distanceTo(routePoints.get(i + 1));
        }
        return total;
    }

    public long actualDurationMinutes(LocalDateTime endTime) {
        if (startedAt == null) {
            return 0L;
        }
        long mins = Duration.between(startedAt, endTime).toMinutes();
        return Math.max(1L, mins);
    }

    private double progressFraction(LocalDateTime at) {
        if (startedAt == null || expectedDropAt == null) {
            return 0.5;
        }
        long total = Math.max(1L, Duration.between(startedAt, expectedDropAt).toMinutes());
        long elapsed = Math.max(1L, Duration.between(startedAt, at).toMinutes());
        double fraction = (double) elapsed / total;
        return Math.max(0.1, Math.min(0.95, fraction));
    }

    public String timelineAsText() {
        StringBuilder sb = new StringBuilder();
        sb.append("  --- Timeline for ").append(id).append(" ---\n");
        for (TimelineEntry entry : timeline) {
            sb.append("  ").append(entry).append('\n');
        }
        return sb.toString();
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Ride other)) {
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
        return String.format("%s [%s -> %s, %s, %s]",
                id, request.getPickup().getName(), currentDrop.getName(),
                request.getVehicleType().getDisplayName(), status);
    }
}
