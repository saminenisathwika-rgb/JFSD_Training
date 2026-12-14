package com.ridehailing.service;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.CaptainStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public class MatchingService {
    public static final double MATCH_RADIUS_KM = 7.5;
    public static final int MAX_REJECTIONS = 3;

    public static final class DispatchResult {
        private final Captain captain;
        private final List<String> offerLog;

        public DispatchResult(Captain captain, List<String> offerLog) {
            this.captain = captain;
            this.offerLog = Collections.unmodifiableList(offerLog);
        }

        public Captain getCaptain() {
            return captain;
        }

        public List<String> getOfferLog() {
            return offerLog;
        }
    }

    private final CaptainService captainService;

    public MatchingService(CaptainService captainService) {
        this.captainService = Objects.requireNonNull(captainService, "CaptainService cannot be null");
    }

    /**
     * Returns null when eligible, or a human-readable reason for ineligibility.
     */
    public String ineligibilityReason(Captain captain, Ride ride, LocalDateTime now) {
        Objects.requireNonNull(captain);
        Objects.requireNonNull(ride);
        Objects.requireNonNull(now);

        if (captain.getStatus() == CaptainStatus.KYC_PENDING) {
            return "KYC pending";
        }
        if (captain.getStatus() == CaptainStatus.OFFLINE) {
            return "offline";
        }
        if (captain.getStatus() == CaptainStatus.ON_RIDE) {
            return "currently on ride " + captain.getCurrentRideId();
        }
        if (captain.getFreeSince() != null && captain.getFreeSince().isAfter(now)) {
            return "not yet free until " + captain.getFreeSince().toLocalTime();
        }
        if (captain.getVehicle().getType() != ride.getRequest().getVehicleType()) {
            return "vehicle mismatch (" + captain.getVehicle().getType().getDisplayName() + ")";
        }
        Location pickup = ride.getRequest().getPickup();
        double distKm = captain.getLocation().distanceTo(pickup);
        if (distKm > MATCH_RADIUS_KM) {
            return String.format("too far (%.1f km at %s)", distKm, captain.getLocation().getName());
        }
        if (ride.getRequest().getPaymentMethod() == PaymentMethod.CASH && captain.isBlockedForCash()) {
            return "blocked for cash rides (owes " + captain.getDuesOwed() + ")";
        }
        if (ride.isCaptainExcluded(captain.getId())) {
            return "already rejected or cancelled this ride";
        }
        return null;
    }

    public DispatchResult dispatch(Ride ride, LocalDateTime now)
            throws NoCaptainAvailableException, InvalidRideStatusException {
        Objects.requireNonNull(ride);
        Objects.requireNonNull(now);

        Location pickup = ride.getRequest().getPickup();
        double tripKm = pickup.distanceTo(ride.getRequest().getDrop());

        List<Captain> eligible = new ArrayList<>();
        List<String> offerLog = new ArrayList<>();

        for (Captain c : captainService.getAll()) {
            String reason = ineligibilityReason(c, ride, now);
            if (reason == null) {
                eligible.add(c);
            } else if (c.getVehicle().getType() == ride.getRequest().getVehicleType()) {
                offerLog.add("Skipped " + c.getName() + " (" + c.getId() + "): " + reason);
            }
        }

        eligible.sort(Comparator
                .comparingDouble((Captain c) -> c.getLocation().distanceTo(pickup))
                .thenComparing(Captain::getId));

        int rejections = 0;
        for (Captain candidate : eligible) {
            double distToPickup = candidate.getLocation().distanceTo(pickup);
            candidate.recordOfferReceived();

            if (tripKm > candidate.getMaxPreferredTripKm()) {
                rejections++;
                ride.excludeCaptain(candidate.getId());
                offerLog.add(String.format("Offered %s (%s, %.2f km away) -> REJECTED (trip %.1f km > max %.1f km)",
                        candidate.getName(), candidate.getId(), distToPickup, tripKm, candidate.getMaxPreferredTripKm()));
                if (rejections >= MAX_REJECTIONS) {
                    ride.cancel(CancellationReason.NO_CAPTAIN_AVAILABLE,
                            CancellationReason.Party.SYSTEM, Money.ZERO, now);
                    throw new NoCaptainAvailableException(
                            "No captain accepted ride " + ride.getId() + " after " + MAX_REJECTIONS + " rejections");
                }
                continue;
            }

            try {
                candidate.acceptRide(ride.getId(), now);
            } catch (CaptainBusyException ex) {
                offerLog.add("Offer failed for " + candidate.getName() + ": " + ex.getMessage());
                continue;
            }

            boolean peak = ServiceArea.isPeakHour(now);
            boolean congested = ServiceArea.isCongestedZone(candidate.getLocation())
                    || ServiceArea.isCongestedZone(pickup);
            long etaMins = candidate.getVehicle().travelMinutes(distToPickup, peak, congested);
            LocalDateTime eta = now.plusMinutes(etaMins);
            ride.assignCaptain(candidate, now, eta);
            offerLog.add(String.format("Offered %s (%s, %.2f km away) -> ACCEPTED (ETA %d min at %s)",
                    candidate.getName(), candidate.getId(), distToPickup, etaMins, eta.toLocalTime()));
            return new DispatchResult(candidate, offerLog);
        }

        ride.cancel(CancellationReason.NO_CAPTAIN_AVAILABLE,
                CancellationReason.Party.SYSTEM, Money.ZERO, now);
        throw new NoCaptainAvailableException(
                "No eligible " + ride.getRequest().getVehicleType().getDisplayName()
                        + " captain available near " + pickup.getName() + " for ride " + ride.getId());
    }
}
