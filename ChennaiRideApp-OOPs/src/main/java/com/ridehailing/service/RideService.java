package com.ridehailing.service;

import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.exception.OutOfServiceAreaException;
import com.ridehailing.exception.PaymentPendingException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideRequest;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.user.User;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.time.SimulatedClock;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Central orchestrator for booking, matching, trip lifecycle, cancellations, and notifications.
 * Holds List<Notifier> and never inspects concrete notifier implementations.
 */
public class RideService {
    public static final double MIN_TRIP_KM = 0.5;
    public static final double MAX_TRIP_KM = 60.0;
    public static final double MAX_PICKUP_DISTANCE_FROM_CUSTOMER_KM = 1.0;
    public static final long FREE_CANCEL_WINDOW_MINUTES = 2;
    public static final long NO_SHOW_WAIT_MINUTES = 5;

    private final SimulatedClock clock;
    private final CaptainService captainService;
    private final FareService fareService;
    private final MatchingService matchingService;
    private final PaymentService paymentService;
    private final List<Notifier> notifiers;
    private final Random random;
    private final List<Ride> allRides = new ArrayList<>();

    public RideService(
            SimulatedClock clock,
            CaptainService captainService,
            FareService fareService,
            MatchingService matchingService,
            PaymentService paymentService,
            List<Notifier> notifiers,
            Random random) {
        this.clock = Objects.requireNonNull(clock);
        this.captainService = Objects.requireNonNull(captainService);
        this.fareService = Objects.requireNonNull(fareService);
        this.matchingService = Objects.requireNonNull(matchingService);
        this.paymentService = Objects.requireNonNull(paymentService);
        this.notifiers = List.copyOf(Objects.requireNonNull(notifiers));
        this.random = Objects.requireNonNull(random);
    }

    public List<Ride> getAllRides() {
        return Collections.unmodifiableList(allRides);
    }

    public Ride bookRide(
            Customer customer,
            Location pickup,
            Location drop,
            VehicleType vehicleType,
            int passengers) throws RideHailingException {
        return bookRide(customer, pickup, drop, vehicleType, passengers, PaymentMethod.CASH);
    }

    public Ride bookRide(
            Customer customer,
            Location pickup,
            Location drop,
            VehicleType vehicleType,
            int passengers,
            PaymentMethod paymentMethod) throws RideHailingException {
        return bookRide(customer, pickup, drop, vehicleType, passengers, paymentMethod, null);
    }

    public Ride bookRide(
            Customer customer,
            Location pickup,
            Location drop,
            VehicleType vehicleType,
            int passengers,
            PaymentMethod paymentMethod,
            String couponCode) throws RideHailingException {
        Objects.requireNonNull(customer, "Customer cannot be null");
        Objects.requireNonNull(pickup, "Pickup cannot be null");
        Objects.requireNonNull(drop, "Drop cannot be null");
        Objects.requireNonNull(vehicleType, "Vehicle type cannot be null");
        Objects.requireNonNull(paymentMethod, "Payment method cannot be null");

        // Rule 1: Chennai Metro boundary
        if (!ServiceArea.isInside(pickup) || !ServiceArea.isInside(drop)) {
            throw new OutOfServiceAreaException(
                    "Pickup or drop outside Chennai Metro service area: " + pickup.getName() + " -> " + drop.getName());
        }

        // Rule 2: Distance between 0.5 km and 60 km
        double distKm = pickup.distanceTo(drop);
        if (distKm < MIN_TRIP_KM || distKm > MAX_TRIP_KM) {
            throw new InvalidBookingException(
                    String.format("Trip distance %.2f km must be between %.1f km and %.1f km",
                            distKm, MIN_TRIP_KM, MAX_TRIP_KM));
        }

        // Rule 3 & 4: Active ride or Payment Pending check
        for (Ride existing : customer.getRideHistory()) {
            if (existing.getStatus() == RideStatus.PAYMENT_PENDING) {
                throw new PaymentPendingException(
                        "Customer " + customer.getName() + " has unpaid ride " + existing.getId()
                                + " (" + existing.getReceipt().getTotal() + ")");
            }
            if (existing.getStatus().isActive()) {
                throw new ActiveRideExistsException(
                        "Customer " + customer.getName() + " already has active ride " + existing.getId());
            }
        }

        // Rule 5: Passenger capacity
        if (!vehicleType.canCarry(passengers)) {
            throw new InvalidBookingException(
                    vehicleType.getDisplayName() + " cannot carry " + passengers + " passenger(s) (max "
                            + vehicleType.getSeatCapacity() + ")");
        }

        // Rule 6: Pickup within 1 km of customer
        if (!customer.getLocation().isWithinKm(pickup, MAX_PICKUP_DISTANCE_FROM_CUSTOMER_KM)) {
            throw new InvalidBookingException(
                    String.format("Pickup %s is %.2f km away from customer location %s (max 1.0 km)",
                            pickup.getName(), customer.getLocation().distanceTo(pickup), customer.getLocation().getName()));
        }

        // Rule 7: Coupon validation
        String normalizedCoupon = (couponCode == null || couponCode.isBlank())
                ? null : couponCode.trim().toUpperCase();
        if (normalizedCoupon != null) {
            if (!FareService.COUPON_FIRSTRIDE.equals(normalizedCoupon)) {
                throw new InvalidBookingException("Unknown coupon code: " + normalizedCoupon);
            }
            if (customer.hasUsedCoupon(normalizedCoupon)) {
                throw new InvalidBookingException("Coupon " + normalizedCoupon + " has already been used by " + customer.getName());
            }
        }

        LocalDateTime now = clock.now();
        int openNear = countOpenRequestsNear(pickup);
        int freeCaptains = captainService.countFreeCaptainsNear(pickup, vehicleType, MatchingService.MATCH_RADIUS_KM);
        FareEstimate estimate = fareService.estimateFare(vehicleType, pickup, drop, now, openNear, freeCaptains);

        RideRequest request = new RideRequest(customer, pickup, drop, vehicleType, passengers, paymentMethod, normalizedCoupon, now);
        Ride ride = new Ride(request, estimate.getSurgeMultiplier(), estimate, random);
        allRides.add(ride);
        customer.addRideToHistory(ride);
        notifyAll(customer, RideEvent.RIDE_REQUESTED,
                "Ride " + ride.getId() + " requested: " + pickup.getName() + " -> " + drop.getName());
        return ride;
    }

    public MatchingService.DispatchResult dispatchRide(Ride ride)
            throws NoCaptainAvailableException, InvalidRideStatusException {
        try {
            MatchingService.DispatchResult result = matchingService.dispatch(ride, clock.now());
            Captain captain = result.getCaptain();
            notifyAll(ride.getRequest().getCustomer(), RideEvent.CAPTAIN_ASSIGNED,
                    "Captain " + captain.getName() + " (" + captain.getVehicle().getRegistrationNumber()
                            + ") assigned to " + ride.getId());
            notifyAll(captain, RideEvent.CAPTAIN_ASSIGNED,
                    "New ride " + ride.getId() + " from " + ride.getRequest().getPickup().getName());
            return result;
        } catch (NoCaptainAvailableException ex) {
            notifyAll(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                    "Ride " + ride.getId() + " cancelled: " + ex.getMessage());
            throw ex;
        }
    }

    public void captainArrived(Ride ride) throws InvalidRideStatusException {
        Objects.requireNonNull(ride);
        if (ride.getCaptain() == null) {
            throw new InvalidRideStatusException("No captain assigned to ride " + ride.getId());
        }
        ride.getCaptain().reachPickup(ride.getRequest().getPickup());
        ride.markArrived(clock.now());
        notifyAll(ride.getRequest().getCustomer(), RideEvent.CAPTAIN_ARRIVED,
                "Captain " + ride.getCaptain().getName() + " has arrived at " + ride.getRequest().getPickup().getName());
    }

    public void startRide(Ride ride, String enteredOtp) throws InvalidRideStatusException, InvalidOtpException {
        Objects.requireNonNull(ride);
        LocalDateTime now = clock.now();
        boolean peak = ServiceArea.isPeakHour(now);
        boolean congested = ServiceArea.isCongestedZone(ride.getRequest().getPickup())
                || ServiceArea.isCongestedZone(ride.getCurrentDrop());
        double distKm = ride.getRequest().getPickup().distanceTo(ride.getCurrentDrop());
        long estMinutes = ride.getCaptain().getVehicle().travelMinutes(distKm, peak, congested);
        try {
            ride.start(enteredOtp, now, estMinutes);
            notifyAll(ride.getRequest().getCustomer(), RideEvent.RIDE_STARTED,
                    "Trip " + ride.getId() + " started towards " + ride.getCurrentDrop().getName());
        } catch (InvalidOtpException ex) {
            if (ride.getStatus() == RideStatus.CANCELLED) {
                ride.getCaptain().releaseFromCancelledRide(now);
                notifyAll(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                        "Ride " + ride.getId() + " auto-cancelled due to 3 wrong OTPs (fee ₹0.00)");
            }
            throw ex;
        }
    }

    public void changeDestination(Ride ride, Location newDrop) throws RideHailingException {
        Objects.requireNonNull(ride);
        Objects.requireNonNull(newDrop);
        if (!ServiceArea.isInside(newDrop)) {
            throw new OutOfServiceAreaException("New destination outside Chennai Metro: " + newDrop.getName());
        }
        LocalDateTime now = clock.now();
        boolean peak = ServiceArea.isPeakHour(now);
        boolean congested = ServiceArea.isCongestedZone(newDrop);
        double remainingDist = ride.getCurrentPosition().distanceTo(newDrop);
        long remainingMins = ride.getCaptain().getVehicle().travelMinutes(remainingDist, peak, congested);
        ride.changeDestination(newDrop, now, remainingMins);
        notifyAll(ride.getRequest().getCustomer(), RideEvent.DESTINATION_CHANGED,
                "Destination updated to " + newDrop.getName() + " for " + ride.getId());
    }

    public void endEarly(Ride ride) throws InvalidRideStatusException {
        Objects.requireNonNull(ride);
        ride.endEarly(clock.now());
        notifyAll(ride.getRequest().getCustomer(), RideEvent.RIDE_ENDED_EARLY,
                "Ride " + ride.getId() + " ended early at " + ride.getCurrentDrop().getName());
    }

    public FareReceipt completeTripAndBuildReceipt(Ride ride) throws InvalidRideStatusException {
        Objects.requireNonNull(ride);
        LocalDateTime now = clock.now();
        ride.reachDestination(now);
        ride.getCaptain().finishRide(ride.getCurrentDrop(), now);
        ride.getRequest().getCustomer().updateLocation(ride.getCurrentDrop());

        double actualKm = ride.actualDistanceKm();
        long actualMinutes = ride.actualDurationMinutes(now);
        Customer customer = ride.getRequest().getCustomer();
        FareReceipt receipt = fareService.buildReceipt(
                ride.getId(),
                ride.getCaptain().getVehicle(),
                actualKm,
                actualMinutes,
                ride.getSurgeMultiplier(),
                ride.getWaitingMinutes(),
                ride.getStartedAt(),
                ride.getRequest().getCouponCode(),
                customer.getOutstandingFees()
        );
        ride.attachReceipt(receipt);
        return receipt;
    }

    public PaymentStatus payRide(Ride ride, Payable payable) throws RideHailingException {
        return paymentService.processPayment(ride, payable);
    }

    public Money cancelByCustomer(Ride ride) throws InvalidRideStatusException {
        Objects.requireNonNull(ride);
        if (!ride.getStatus().canBeCancelled()) {
            throw new InvalidRideStatusException("Ride " + ride.getId() + " cannot be cancelled in status " + ride.getStatus());
        }
        LocalDateTime now = clock.now();
        Money fee = Money.ZERO;
        Captain assignedCaptain = ride.getCaptain();

        if (ride.getStatus() == RideStatus.CAPTAIN_ARRIVED) {
            fee = ride.getRequest().getVehicleType().getLateCancelFee();
        } else if (ride.getStatus() == RideStatus.CAPTAIN_ASSIGNED) {
            long minsSinceAssign = Duration.between(ride.getAssignedAt(), now).toMinutes();
            if (minsSinceAssign > FREE_CANCEL_WINDOW_MINUTES) {
                fee = ride.getRequest().getVehicleType().getLateCancelFee();
            }
        }

        ride.cancel(CancellationReason.CUSTOMER_CHANGED_PLANS, CancellationReason.Party.CUSTOMER, fee, now);
        if (assignedCaptain != null) {
            assignedCaptain.releaseFromCancelledRide(now);
            if (!fee.isZero()) {
                ride.getRequest().getCustomer().addOutstandingFee(new OutstandingFee(
                        ride.getId(), assignedCaptain, fee, CancellationReason.CUSTOMER_CHANGED_PLANS, now));
            }
            notifyAll(assignedCaptain, RideEvent.RIDE_CANCELLED,
                    "Customer cancelled " + ride.getId() + (fee.isZero() ? "" : " (late fee " + fee + ")"));
        }
        notifyAll(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                "Ride " + ride.getId() + " cancelled (fee " + fee + ")");
        return fee;
    }

    public void cancelByCaptain(Ride ride) throws InvalidRideStatusException {
        Objects.requireNonNull(ride);
        Captain captain = ride.getCaptain();
        if (captain == null || ride.getStatus() != RideStatus.CAPTAIN_ASSIGNED) {
            throw new InvalidRideStatusException("Captain can only cancel an assigned ride before arrival");
        }
        LocalDateTime now = clock.now();
        captain.releaseFromCancelledRide(now);
        ride.reopenForMatching(captain, now);
        notifyAll(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                "Captain " + captain.getName() + " cancelled " + ride.getId() + "; re-matching in progress");
    }

    public Money markCustomerNoShow(Ride ride) throws InvalidRideStatusException {
        Objects.requireNonNull(ride);
        if (ride.getStatus() != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("No-show applies only after captain arrival, current: " + ride.getStatus());
        }
        LocalDateTime now = clock.now();
        long waited = Duration.between(ride.getArrivedAt(), now).toMinutes();
        if (waited < NO_SHOW_WAIT_MINUTES) {
            throw new InvalidRideStatusException(
                    "Captain must wait at least " + NO_SHOW_WAIT_MINUTES + " minutes before marking no-show (waited " + waited + " min)");
        }
        Captain captain = ride.getCaptain();
        Money fee = ride.getRequest().getVehicleType().getNoShowFee();
        ride.cancel(CancellationReason.CUSTOMER_NO_SHOW, CancellationReason.Party.CAPTAIN, fee, now);
        captain.releaseFromCancelledRide(now);
        ride.getRequest().getCustomer().addOutstandingFee(new OutstandingFee(
                ride.getId(), captain, fee, CancellationReason.CUSTOMER_NO_SHOW, now));

        notifyAll(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                "Ride " + ride.getId() + " cancelled as no-show; fee " + fee + " carried forward");
        notifyAll(captain, RideEvent.RIDE_CANCELLED,
                "Customer no-show on " + ride.getId() + "; fee " + fee + " credited on next ride");
        return fee;
    }

    private int countOpenRequestsNear(Location pickup) {
        int count = 0;
        for (Ride r : allRides) {
            if (r.getStatus() == RideStatus.REQUESTED
                    && r.getRequest().getPickup().isWithinKm(pickup, MatchingService.MATCH_RADIUS_KM)) {
                count++;
            }
        }
        return count;
    }

    private void notifyAll(User user, RideEvent event, String message) {
        for (Notifier notifier : notifiers) {
            if (notifier.handles(event)) {
                notifier.notify(user, event, message);
            }
        }
    }
}
