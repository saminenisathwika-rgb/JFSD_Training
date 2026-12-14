package com.ridehailing.app;

import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.CashPayment;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.payment.UpiPayment;
import com.ridehailing.model.payment.WalletPayment;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.service.MatchingService;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Simulates one full working day in Chennai across all 12 required scenarios.
 */
public class ChennaiRideApp {

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        LocalDateTime dayStart = LocalDateTime.of(2026, 12, 13, 8, 30);
        ChennaiWorld world = new ChennaiWorld(dayStart, 42L);
        List<Ride> completedRides = new ArrayList<>();

        System.out.println("==================================================================");
        System.out.println("         CHENNAI RIDE APP - SIMULATED DAY REPORT");
        System.out.println("==================================================================\n");

        // 1. Fare estimates for Egmore -> Tambaram at 9:10 AM
        world.clock.setTime(LocalDateTime.of(2026, 12, 13, 9, 10));
        System.out.println("[1] FARE ESTIMATES: Egmore -> Tambaram at " + world.clock.now().toLocalTime());
        List<FareEstimate> estimates = world.fareService.estimateAllVehicles(
                ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM, world.clock.now(), 0, world.captainService);
        for (FareEstimate est : estimates) {
            System.out.println("  " + est);
        }
        System.out.println();

        // 2. Happy path: Cab Economy Egmore -> Tambaram paid by Wallet
        System.out.println("[2] HAPPY PATH: Cab Economy (Egmore -> Tambaram) paid by Wallet");
        try {
            // Temporarily raise short-trip captain or note rejection in #3; here let's use T. Nagar -> Chennai Airport
            // Wait: Scenario 2 asks for Egmore -> Tambaram Cab Economy; ecoCapHighDues is skipped on Cash,
            // for Wallet ecoCapShortTrip rejects (> 12 km) and ecoCapHighDues or ecoCapMain accepts.
            // Let's keep ecoCapHighDues blocked on CASH in #9 and let ecoCapMain take #2 by placing ecoCapHighDues offline until #9 or at Anna Nagar.
            Ride r2 = world.rideService.bookRide(
                    world.arun, ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM,
                    VehicleType.CAB_ECONOMY, 2, PaymentMethod.WALLET);
            MatchingService.DispatchResult dr2 = world.rideService.dispatchRide(r2);
            System.out.println("  Offer log:");
            dr2.getOfferLog().forEach(line -> System.out.println("    " + line));

            world.clock.setTime(r2.getExpectedArrivalAt().plusMinutes(1));
            world.rideService.captainArrived(r2);

            world.clock.advanceMinutes(2);
            world.rideService.startRide(r2, r2.revealOtpTo(world.arun));

            world.clock.setTime(r2.getExpectedDropAt().plusMinutes(1));
            FareReceipt rec2 = world.rideService.completeTripAndBuildReceipt(r2);
            world.rideService.payRide(r2, new WalletPayment(world.arun));
            completedRides.add(r2);
            System.out.println(r2.timelineAsText());
            System.out.println(rec2.formatText());
        } catch (RideHailingException ex) {
            System.out.println("  [BUSINESS RULE] " + ex.getMessage());
        }

        // 3. Rejections: Long trip where nearest captain rejects (maxPreferredTripKm) and next accepts
        System.out.println("[3] CAPTAIN REJECTION: Long trip Chennai Central -> Tambaram (ecoCapShortTrip max 12 km)");
        try {
            world.clock.advanceMinutes(10);
            world.arun.updateLocation(ChennaiPlaces.CHENNAI_CENTRAL);
            Ride r3 = world.rideService.bookRide(
                    world.arun, ChennaiPlaces.CHENNAI_CENTRAL, ChennaiPlaces.TAMBARAM,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.CASH);
            MatchingService.DispatchResult dr3 = world.rideService.dispatchRide(r3);
            dr3.getOfferLog().forEach(line -> System.out.println("  " + line));
            // Complete r3 cleanly
            world.clock.setTime(r3.getExpectedArrivalAt());
            world.rideService.captainArrived(r3);
            world.clock.advanceMinutes(1);
            world.rideService.startRide(r3, r3.revealOtpTo(world.arun));
            world.clock.setTime(r3.getExpectedDropAt());
            world.rideService.completeTripAndBuildReceipt(r3);
            world.rideService.payRide(r3, new CashPayment());
            completedRides.add(r3);
            System.out.println("  Ride " + r3.getId() + " completed via " + r3.getCaptain().getName() + "\n");
        } catch (RideHailingException ex) {
            System.out.println("  [BUSINESS RULE] " + ex.getMessage() + "\n");
        }

        // 4. Late cancellation: Customer cancels 4 minutes after assignment; fee carried forward to next ride
        System.out.println("[4] LATE CANCELLATION: Divya cancels 4 min after assignment -> fee carried to next ride");
        try {
            world.clock.advanceMinutes(10);
            world.divya.updateLocation(ChennaiPlaces.T_NAGAR);
            Ride r4 = world.rideService.bookRide(
                    world.divya, ChennaiPlaces.T_NAGAR, ChennaiPlaces.GUINDY,
                    VehicleType.AUTO, 2, PaymentMethod.CASH);
            world.rideService.dispatchRide(r4);
            world.clock.advanceMinutes(4);
            Money cancelFee = world.rideService.cancelByCustomer(r4);
            System.out.println("  Cancelled " + r4.getId() + " -> Late fee recorded: " + cancelFee
                    + " (Customer outstanding: " + world.divya.getTotalOutstandingFees() + ")");

            // Next ride picks up the outstanding fee
            world.clock.advanceMinutes(5);
            Ride r4Next = world.rideService.bookRide(
                    world.divya, ChennaiPlaces.T_NAGAR, ChennaiPlaces.MYLAPORE,
                    VehicleType.AUTO, 1, PaymentMethod.WALLET);
            world.rideService.dispatchRide(r4Next);
            world.clock.setTime(r4Next.getExpectedArrivalAt());
            world.rideService.captainArrived(r4Next);
            world.clock.advanceMinutes(1);
            world.rideService.startRide(r4Next, r4Next.revealOtpTo(world.divya));
            world.clock.setTime(r4Next.getExpectedDropAt());
            FareReceipt rec4 = world.rideService.completeTripAndBuildReceipt(r4Next);
            world.rideService.payRide(r4Next, new WalletPayment(world.divya));
            completedRides.add(r4Next);
            System.out.println(rec4.formatText());
        } catch (RideHailingException ex) {
            System.out.println("  [BUSINESS RULE] " + ex.getMessage() + "\n");
        }

        // 5. No-show: Captain waits 5 minutes at pickup and cancels; fee carried forward
        System.out.println("[5] NO-SHOW: Captain waits 5 min at pickup & cancels; fee carried forward");
        try {
            world.clock.advanceMinutes(10);
            world.karthik.updateLocation(ChennaiPlaces.GUINDY);
            Ride r5 = world.rideService.bookRide(
                    world.karthik, ChennaiPlaces.GUINDY, ChennaiPlaces.VELACHERY,
                    VehicleType.BIKE, 1, PaymentMethod.WALLET);
            world.rideService.dispatchRide(r5);
            world.clock.setTime(r5.getExpectedArrivalAt());
            world.rideService.captainArrived(r5);
            world.clock.advanceMinutes(5);
            Money noShowFee = world.rideService.markCustomerNoShow(r5);
            System.out.println("  No-show fee applied to Karthik: " + noShowFee
                    + " (Total outstanding: " + world.karthik.getTotalOutstandingFees() + ")");

            // Karthik's next ride includes no-show fee
            world.clock.advanceMinutes(5);
            Ride r5Next = world.rideService.bookRide(
                    world.karthik, ChennaiPlaces.GUINDY, ChennaiPlaces.CHROMEPET,
                    VehicleType.BIKE, 1, PaymentMethod.CASH);
            world.rideService.dispatchRide(r5Next);
            world.clock.setTime(r5Next.getExpectedArrivalAt());
            world.rideService.captainArrived(r5Next);
            world.clock.advanceMinutes(1);
            world.rideService.startRide(r5Next, r5Next.revealOtpTo(world.karthik));
            world.clock.setTime(r5Next.getExpectedDropAt());
            FareReceipt rec5 = world.rideService.completeTripAndBuildReceipt(r5Next);
            world.rideService.payRide(r5Next, new CashPayment());
            completedRides.add(r5Next);
            System.out.println(rec5.formatText());
        } catch (RideHailingException ex) {
            System.out.println("  [BUSINESS RULE] " + ex.getMessage() + "\n");
        }

        // 6. Wrong OTP twice then right; then separate ride with 3 wrong OTPs (auto-cancelled)
        System.out.println("[6] OTP VERIFICATION: 2 wrong + 1 right, then 3 wrong (auto-cancelled)");
        try {
            world.clock.advanceMinutes(10);
            world.meera.updateLocation(ChennaiPlaces.ANNA_NAGAR);
            Ride r6a = world.rideService.bookRide(
                    world.meera, ChennaiPlaces.ANNA_NAGAR, ChennaiPlaces.KOYAMBEDU,
                    VehicleType.BIKE, 1, PaymentMethod.WALLET);
            world.rideService.dispatchRide(r6a);
            world.clock.setTime(r6a.getExpectedArrivalAt());
            world.rideService.captainArrived(r6a);
            for (int attempt = 1; attempt <= 2; attempt++) {
                try {
                    world.rideService.startRide(r6a, "0000");
                } catch (InvalidOtpException ex) {
                    System.out.println("  [BUSINESS RULE] Attempt " + attempt + ": " + ex.getMessage());
                }
            }
            world.rideService.startRide(r6a, r6a.revealOtpTo(world.meera));
            System.out.println("  3rd attempt succeeded -> Ride status: " + r6a.getStatus());
            world.clock.setTime(r6a.getExpectedDropAt());
            world.rideService.completeTripAndBuildReceipt(r6a);
            world.rideService.payRide(r6a, new WalletPayment(world.meera));
            completedRides.add(r6a);

            // Second ride: 3 wrong OTPs
            world.clock.advanceMinutes(10);
            Ride r6b = world.rideService.bookRide(
                    world.meera, ChennaiPlaces.KOYAMBEDU, ChennaiPlaces.EGMORE,
                    VehicleType.BIKE, 1, PaymentMethod.WALLET);
            world.rideService.dispatchRide(r6b);
            world.clock.setTime(r6b.getExpectedArrivalAt());
            world.rideService.captainArrived(r6b);
            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    world.rideService.startRide(r6b, "9999");
                } catch (InvalidOtpException ex) {
                    System.out.println("  [BUSINESS RULE] Ride " + r6b.getId() + " attempt " + attempt + ": " + ex.getMessage());
                }
            }
            System.out.println("  Ride " + r6b.getId() + " final status: " + r6b.getStatus()
                    + ", reason: " + r6b.getCancellationReason() + ", fee: " + r6b.getCancellationFee() + "\n");
        } catch (RideHailingException ex) {
            System.out.println("  [BUSINESS RULE] " + ex.getMessage() + "\n");
        }

        // 7. Change destination mid-trip & End early on another ride
        System.out.println("[7] MID-TRIP CHANGES: Change destination & End early");
        try {
            world.clock.advanceMinutes(10);
            world.arun.updateLocation(ChennaiPlaces.CHROMEPET);
            Ride r7a = world.rideService.bookRide(
                    world.arun, ChennaiPlaces.CHROMEPET, ChennaiPlaces.GUINDY,
                    VehicleType.CAB_PREMIUM, 3, PaymentMethod.WALLET);
            world.rideService.dispatchRide(r7a);
            world.clock.setTime(r7a.getExpectedArrivalAt());
            world.rideService.captainArrived(r7a);
            world.rideService.startRide(r7a, r7a.revealOtpTo(world.arun));
            world.clock.advanceMinutes(6);
            world.rideService.changeDestination(r7a, ChennaiPlaces.PERUNGUDI);
            world.clock.setTime(r7a.getExpectedDropAt());
            FareReceipt rec7a = world.rideService.completeTripAndBuildReceipt(r7a);
            world.rideService.payRide(r7a, new WalletPayment(world.arun));
            completedRides.add(r7a);
            System.out.println("  Change-destination ride " + r7a.getId()
                    + " actual distance: " + String.format("%.2f km", r7a.actualDistanceKm())
                    + ", total: " + rec7a.getTotal());

            // End early on another ride (Velu Cab is at Tambaram, Divya books Tambaram -> Egmore and ends early)
            world.clock.advanceMinutes(10);
            world.divya.updateLocation(ChennaiPlaces.TAMBARAM);
            Ride r7b = world.rideService.bookRide(
                    world.divya, ChennaiPlaces.TAMBARAM, ChennaiPlaces.EGMORE,
                    VehicleType.CAB_ECONOMY, 2, PaymentMethod.WALLET);
            world.rideService.dispatchRide(r7b);
            world.clock.setTime(r7b.getExpectedArrivalAt());
            world.rideService.captainArrived(r7b);
            world.rideService.startRide(r7b, r7b.revealOtpTo(world.divya));
            world.clock.advanceMinutes(15);
            world.rideService.endEarly(r7b);
            FareReceipt rec7b = world.rideService.completeTripAndBuildReceipt(r7b);
            world.rideService.payRide(r7b, new WalletPayment(world.divya));
            completedRides.add(r7b);
            System.out.println("  Ended-early ride " + r7b.getId()
                    + " actual distance: " + String.format("%.2f km", r7b.actualDistanceKm())
                    + ", total: " + rec7b.getTotal() + "\n");
        } catch (RideHailingException ex) {
            System.out.println("  [BUSINESS RULE] " + ex.getMessage() + "\n");
        }

        // 8. UPI failure during outage -> PAYMENT_PENDING -> booking refused -> retry Cash succeeds
        System.out.println("[8] UPI OUTAGE & RETRY: Fails -> PAYMENT_PENDING -> Booking refused -> Cash retry succeeds");
        try {
            world.clock.setTime(LocalDateTime.of(2026, 12, 13, 15, 0));
            world.karthik.updateLocation(ChennaiPlaces.PERUNGUDI);
            Ride r8 = world.rideService.bookRide(
                    world.karthik, ChennaiPlaces.PERUNGUDI, ChennaiPlaces.CHENNAI_AIRPORT,
                    VehicleType.CAB_PREMIUM, 2, PaymentMethod.UPI);
            world.rideService.dispatchRide(r8);
            world.clock.setTime(r8.getExpectedArrivalAt());
            world.rideService.captainArrived(r8);
            world.rideService.startRide(r8, r8.revealOtpTo(world.karthik));
            world.clock.setTime(r8.getExpectedDropAt());
            world.rideService.completeTripAndBuildReceipt(r8);

            LocalDateTime outageStart = world.clock.now().minusMinutes(5);
            LocalDateTime outageEnd = world.clock.now().plusMinutes(15);
            PaymentStatus upiStatus = world.rideService.payRide(
                    r8, new UpiPayment(world.karthik.getUpiId(), world.clock, world.random, outageStart, outageEnd));
            System.out.println("  UPI attempt status: " + upiStatus + ", Ride status: " + r8.getStatus());

            try {
                world.karthik.updateLocation(ChennaiPlaces.CHENNAI_AIRPORT);
                world.rideService.bookRide(
                        world.karthik, ChennaiPlaces.CHENNAI_AIRPORT, ChennaiPlaces.GUINDY,
                        VehicleType.BIKE, 1, PaymentMethod.CASH);
            } catch (RideHailingException ex) {
                System.out.println("  [BUSINESS RULE] Blocked new booking: " + ex.getMessage());
            }

            PaymentStatus retryStatus = world.rideService.payRide(r8, new CashPayment());
            completedRides.add(r8);
            System.out.println("  Retry with Cash status: " + retryStatus + ", Ride status: " + r8.getStatus() + "\n");
        } catch (RideHailingException ex) {
            System.out.println("  [BUSINESS RULE] " + ex.getMessage() + "\n");
        }

        // 9. Cash dues: Captain crosses ₹500 dues and is skipped for next cash ride
        System.out.println("[9] CASH DUES BLOCK: Captain crosses ₹500 dues and is skipped for next cash ride");
        try {
            world.clock.setTime(LocalDateTime.of(2026, 12, 13, 17, 30));
            // autoCapNearTNagar started at ₹475 dues and is at Mylapore (~3.5 km from T_NAGAR);
            // let Arun book T_NAGAR -> GUINDY in Cash so Murugan Auto crosses ₹500 and finishes at GUINDY.
            world.arun.updateLocation(ChennaiPlaces.T_NAGAR);
            Ride r9a = world.rideService.bookRide(
                    world.arun, ChennaiPlaces.T_NAGAR, ChennaiPlaces.GUINDY,
                    VehicleType.AUTO, 2, PaymentMethod.CASH);
            world.rideService.dispatchRide(r9a);
            world.clock.setTime(r9a.getExpectedArrivalAt());
            world.rideService.captainArrived(r9a);
            world.rideService.startRide(r9a, r9a.revealOtpTo(world.arun));
            world.clock.setTime(r9a.getExpectedDropAt());
            world.rideService.completeTripAndBuildReceipt(r9a);
            world.rideService.payRide(r9a, new CashPayment());
            completedRides.add(r9a);
            System.out.println("  After cash ride, " + r9a.getCaptain().getName()
                    + " dues = " + r9a.getCaptain().getDuesOwed()
                    + " (blockedForCash=" + r9a.getCaptain().isBlockedForCash() + ")");

            // Next cash ride from GUINDY: Murugan Auto is skipped (dues > ₹500), Ravi Auto at GUINDY accepts!
            world.divya.updateLocation(ChennaiPlaces.GUINDY);
            Ride r9b = world.rideService.bookRide(
                    world.divya, ChennaiPlaces.GUINDY, ChennaiPlaces.VELACHERY,
                    VehicleType.AUTO, 1, PaymentMethod.CASH);
            String reason = world.matchingService.ineligibilityReason(world.autoCapNearTNagar, r9b, world.clock.now());
            System.out.println("  Ineligibility check for " + world.autoCapNearTNagar.getName() + ": " + reason);
            MatchingService.DispatchResult dr9b = world.rideService.dispatchRide(r9b);
            dr9b.getOfferLog().forEach(line -> System.out.println("    " + line));
            world.clock.setTime(r9b.getExpectedArrivalAt());
            world.rideService.captainArrived(r9b);
            world.rideService.startRide(r9b, r9b.revealOtpTo(world.divya));
            world.clock.setTime(r9b.getExpectedDropAt());
            world.rideService.completeTripAndBuildReceipt(r9b);
            world.rideService.payRide(r9b, new CashPayment());
            completedRides.add(r9b);
            System.out.println();
        } catch (RideHailingException ex) {
            System.out.println("  [BUSINESS RULE] " + ex.getMessage() + "\n");
        }

        // 10. Night ride at 11:30 PM with FIRSTRIDE coupon
        System.out.println("[10] NIGHT RIDE (11:30 PM) with FIRSTRIDE coupon");
        try {
            world.clock.setTime(LocalDateTime.of(2026, 12, 13, 23, 30));
            world.meera.updateLocation(ChennaiPlaces.CHENNAI_AIRPORT);
            Ride r10 = world.rideService.bookRide(
                    world.meera, ChennaiPlaces.CHENNAI_AIRPORT, ChennaiPlaces.ADYAR,
                    VehicleType.CAB_PREMIUM, 2, PaymentMethod.UPI, "FIRSTRIDE");
            world.rideService.dispatchRide(r10);
            world.clock.setTime(r10.getExpectedArrivalAt());
            world.rideService.captainArrived(r10);
            world.rideService.startRide(r10, r10.revealOtpTo(world.meera));
            world.clock.setTime(r10.getExpectedDropAt());
            FareReceipt rec10 = world.rideService.completeTripAndBuildReceipt(r10);
            world.rideService.payRide(r10, new UpiPayment(world.meera.getUpiId(), world.clock, world.random));
            completedRides.add(r10);
            System.out.println(rec10.formatText());
        } catch (RideHailingException ex) {
            System.out.println("  [BUSINESS RULE] " + ex.getMessage() + "\n");
        }

        // 11. Ratings for every completed ride, leaderboard and flagged captains
        System.out.println("[11] RATINGS, LEADERBOARD & FLAGGED CAPTAINS");
        int[] capStars = {5, 4, 5, 5, 4, 5, 4, 5, 2, 5};
        int[] cusStars = {5, 5, 4, 5, 5, 4, 5, 5, 4, 5};
        for (int i = 0; i < completedRides.size(); i++) {
            Ride ride = completedRides.get(i);
            if (ride.getStatus() == RideStatus.COMPLETED) {
                try {
                    world.ratingService.rateCaptain(ride, capStars[i % capStars.length]);
                    world.ratingService.rateCustomer(ride, cusStars[i % cusStars.length]);
                } catch (RideHailingException ex) {
                    System.out.println("  [BUSINESS RULE] " + ex.getMessage());
                }
            }
        }
        System.out.println("  Captain Leaderboard:");
        for (Captain c : world.ratingService.leaderboard()) {
            System.out.printf("    %-18s (%s) | Avg: %.2f (%d ratings) | Acceptance: %.1f%%%n",
                    c.getName(), c.getId(), c.getAverageRating(), c.getRatingCount(), c.getAcceptanceRatePercent());
        }
        System.out.println("  Flagged Captains (< 4.0 avg with >= 5 ratings):");
        List<Captain> flagged = world.ratingService.flaggedCaptains();
        if (flagged.isEmpty()) {
            System.out.println("    (none)");
        } else {
            for (Captain c : flagged) {
                System.out.printf("    FLAGGED: %s (%s) avg=%.2f across %d ratings%n",
                        c.getName(), c.getId(), c.getAverageRating(), c.getRatingCount());
            }
        }
        System.out.println();

        // 12. End-of-day earnings report
        System.out.println("[12] " + world.earningsService.formatReport(world.captainService));
    }
}
