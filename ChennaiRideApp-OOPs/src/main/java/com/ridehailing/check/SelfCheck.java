package com.ridehailing.check;

import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.OutOfServiceAreaException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.CashPayment;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.WalletPayment;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.FareService;
import com.ridehailing.service.MatchingService;
import com.ridehailing.service.PaymentService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;
import com.ridehailing.time.SimulatedClock;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

/**
 * Self-contained test runner covering all 25+ required checks plus worked examples 1, 2, and 3.
 */
public class SelfCheck {
    private int passed = 0;
    private int failed = 0;

    public void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS | " + name);
        } else {
            failed++;
            System.out.println("FAIL | " + name);
        }
    }

    public int getPassed() {
        return passed;
    }

    public int getFailed() {
        return failed;
    }

    public static void main(String[] args) throws Exception {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        SelfCheck sc = new SelfCheck();
        sc.runAll();
        System.out.println("--------------------------------------------------");
        System.out.printf("SelfCheck Summary: %d PASSED, %d FAILED (Total %d)%n",
                sc.passed, sc.failed, sc.passed + sc.failed);
        if (sc.failed > 0) {
            System.exit(1);
        }
    }

    public void runAll() throws Exception {
        // 1. Money.of("10.005") -> ₹10.01
        check("1. Money.of(\"10.005\") rounds HALF_UP to ₹10.01",
                Money.of("10.005").toString().equals("\u20B910.01"));

        // 2. Money.of(10).minus(Money.of(20)) -> IllegalArgumentException
        boolean negThrew = false;
        try {
            Money.of(10).minus(Money.of(20));
        } catch (IllegalArgumentException ex) {
            negThrew = true;
        }
        check("2. Money.of(10).minus(Money.of(20)) throws IllegalArgumentException", negThrew);

        // 3. Invalid number plate
        boolean plateThrew = false;
        try {
            new Bike("KA-01-AB-1234", "Splendor");
        } catch (IllegalArgumentException ex) {
            plateThrew = true;
        }
        check("3. Non-TN plate throws IllegalArgumentException", plateThrew);

        // 4. Bike, 1 km, 3 min -> minimum fare ₹25.00
        Bike bike = new Bike("TN-09-AB-1111", "Splendor");
        check("4. Bike 1 km 3 min returns minimum fare ₹25.00",
                bike.calculateBaseFare(1.0, 3).equals(Money.of(25)));

        // 5. Worked Example 1: Day CabEconomy, 10 km, 25 min, no surge -> ₹238.88
        FareService fareService = new FareService();
        CabEconomy cabEco = new CabEconomy("TN-09-EF-1111", "Dzire");
        FareReceipt ex1 = fareService.buildReceipt(
                "EX-1", cabEco, 10.0, 25L, 1.0, 0L,
                LocalDateTime.of(2026, 12, 13, 14, 0), null, List.of());
        check("5. Worked Example 1 total == ₹238.88",
                ex1.getTotal().equals(Money.of("238.88")));

        // 6. Worked Example 2: Night Auto, 8 km, 20 min, surge 1.2, waited 6 min, FIRSTRIDE, ₹25 old fee -> ₹178.00
        Auto auto = new Auto("TN-09-CD-1111", "Bajaj RE");
        Captain noShowCap = new Captain("Old Cap", "+91 98401 00001", ChennaiPlaces.EGMORE, auto);
        OutstandingFee oldFee = new OutstandingFee("OLD-1", noShowCap, Money.of(25),
                CancellationReason.CUSTOMER_NO_SHOW, LocalDateTime.of(2026, 12, 13, 20, 0));
        FareReceipt ex2 = fareService.buildReceipt(
                "EX-2", auto, 8.0, 20L, 1.2, 6L,
                LocalDateTime.of(2026, 12, 13, 23, 30), "FIRSTRIDE", List.of(oldFee));
        check("6. Worked Example 2 total == ₹178.00",
                ex2.getTotal().equals(Money.of("178.00")));

        // 7. Surge: peak, hotspot, 4 open requests, 2 free captains -> 1.8
        double surge7 = fareService.calculateSurge(
                ChennaiPlaces.CHENNAI_CENTRAL, VehicleType.CAB_ECONOMY,
                LocalDateTime.of(2026, 12, 13, 9, 0), 4, 2);
        check("7. Surge peak+hotspot+4 open+2 free == 1.8", Double.compare(surge7, 1.8) == 0);

        // 8. Surge with 0 free captains at 3 PM -> 1.5
        double surge8 = fareService.calculateSurge(
                ChennaiPlaces.EGMORE, VehicleType.BIKE,
                LocalDateTime.of(2026, 12, 13, 15, 0), 0, 0);
        check("8. Surge 0 free captains at 3 PM == 1.5", Double.compare(surge8, 1.5) == 0);

        // Setup services for lifecycle checks 9..25
        LocalDateTime t0 = LocalDateTime.of(2026, 12, 13, 10, 0);
        SimulatedClock clock = new SimulatedClock(t0);
        NotificationLog nLog = new NotificationLog(clock);
        PushNotifier push = new PushNotifier(nLog);
        SmsNotifier sms = new SmsNotifier(nLog);
        CaptainService capSvc = new CaptainService();
        EarningsService earnSvc = new EarningsService();
        PaymentService paySvc = new PaymentService(clock, earnSvc, List.of(push, sms));
        MatchingService matchSvc = new MatchingService(capSvc);
        RatingService rateSvc = new RatingService(capSvc);
        RideService rideSvc = new RideService(clock, capSvc, fareService, matchSvc, paySvc, List.of(push, sms), new Random(7L));

        Captain cEco = capSvc.register(new Captain("Cap Eco", "+91 98401 55501", ChennaiPlaces.EGMORE,
                new CabEconomy("TN-09-AA-1001", "Dzire")));
        cEco.verifyKyc();
        cEco.goOnline(ChennaiPlaces.EGMORE, t0);

        Customer cus1 = new Customer("Test Cus 1", "+91 98401 66601", ChennaiPlaces.EGMORE, "c1@ok", Money.of(500));
        Customer cus2 = new Customer("Test Cus 2", "+91 98401 66602", ChennaiPlaces.EGMORE, "c2@ok", Money.of(50));

        // 9. Booking with an active ride -> ActiveRideExistsException
        Ride r9 = rideSvc.bookRide(cus1, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR, VehicleType.CAB_ECONOMY, 2);
        boolean activeThrew = false;
        try {
            rideSvc.bookRide(cus1, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY, VehicleType.CAB_ECONOMY, 1);
        } catch (ActiveRideExistsException ex) {
            activeThrew = true;
        }
        check("9. Booking with active ride throws ActiveRideExistsException", activeThrew);

        // 10. 4 passengers on Auto -> InvalidBookingException
        boolean capThrew = false;
        try {
            rideSvc.bookRide(cus2, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR, VehicleType.AUTO, 4);
        } catch (InvalidBookingException ex) {
            capThrew = true;
        }
        check("10. 4 passengers on Auto throws InvalidBookingException", capThrew);

        // 11. Calling start() while CAPTAIN_ASSIGNED -> InvalidRideStatusException
        rideSvc.dispatchRide(r9);
        boolean startAssignedThrew = false;
        try {
            r9.start(r9.revealOtpTo(cus1), clock.now(), 10);
        } catch (InvalidRideStatusException ex) {
            startAssignedThrew = true;
        }
        check("11. Calling start() while CAPTAIN_ASSIGNED throws InvalidRideStatusException", startAssignedThrew);

        // 12. Cancelling IN_PROGRESS ride -> InvalidRideStatusException
        clock.setTime(r9.getExpectedArrivalAt());
        rideSvc.captainArrived(r9);
        rideSvc.startRide(r9, r9.revealOtpTo(cus1));
        boolean cancelInProgressThrew = false;
        try {
            rideSvc.cancelByCustomer(r9);
        } catch (InvalidRideStatusException ex) {
            cancelInProgressThrew = true;
        }
        check("12. Cancelling IN_PROGRESS ride throws InvalidRideStatusException", cancelInProgressThrew);

        // 19. Captain on a ride calls goOffline() -> CaptainBusyException
        boolean offlineBusyThrew = false;
        try {
            cEco.goOffline();
        } catch (CaptainBusyException ex) {
            offlineBusyThrew = true;
        }
        check("19. Captain on a ride calling goOffline() throws CaptainBusyException", offlineBusyThrew);

        // 14. Changing destination twice -> second call throws
        clock.advanceMinutes(3);
        rideSvc.changeDestination(r9, ChennaiPlaces.GUINDY);
        boolean secondChangeThrew = false;
        try {
            rideSvc.changeDestination(r9, ChennaiPlaces.VELACHERY);
        } catch (IllegalStateException ex) {
            secondChangeThrew = true;
        }
        check("14. Changing destination twice throws IllegalStateException", secondChangeThrew);

        // Complete r9 for check 17
        clock.setTime(r9.getExpectedDropAt());
        rideSvc.completeTripAndBuildReceipt(r9);
        rideSvc.payRide(r9, new CashPayment());

        // 17. Paying COMPLETED ride again -> InvalidRideStatusException
        boolean repayThrew = false;
        try {
            rideSvc.payRide(r9, new CashPayment());
        } catch (InvalidRideStatusException ex) {
            repayThrew = true;
        }
        check("17. Paying COMPLETED ride again throws InvalidRideStatusException", repayThrew);

        // 13. Third wrong OTP -> CANCELLED with OTP_FAILED, fee ₹0
        Captain cBike = capSvc.register(new Captain("Cap Bike", "+91 98401 55502", ChennaiPlaces.EGMORE,
                new Bike("TN-09-BB-1001", "Splendor")));
        cBike.verifyKyc();
        cBike.goOnline(ChennaiPlaces.EGMORE, clock.now());

        cus1.updateLocation(ChennaiPlaces.EGMORE);
        Ride r13 = rideSvc.bookRide(cus1, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR, VehicleType.BIKE, 1);
        rideSvc.dispatchRide(r13);
        clock.setTime(r13.getExpectedArrivalAt());
        rideSvc.captainArrived(r13);
        for (int i = 0; i < 3; i++) {
            try {
                rideSvc.startRide(r13, "0000");
            } catch (InvalidOtpException ignored) {
            }
        }
        check("13. Third wrong OTP cancels ride with OTP_FAILED and fee ₹0",
                r13.getStatus() == RideStatus.CANCELLED
                        && r13.getCancellationReason() == CancellationReason.OTP_FAILED
                        && r13.getCancellationFee().isZero());

        // 20. Rating a cancelled ride -> InvalidRideStatusException
        boolean rateCancelledThrew = false;
        try {
            rateSvc.rateCaptain(r13, 5);
        } catch (InvalidRideStatusException ex) {
            rateCancelledThrew = true;
        }
        check("20. Rating a cancelled ride throws InvalidRideStatusException", rateCancelledThrew);

        // 15. Customer cancels within 2 min -> fee ₹0
        cus1.updateLocation(ChennaiPlaces.EGMORE);
        Ride r15 = rideSvc.bookRide(cus1, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR, VehicleType.BIKE, 1);
        rideSvc.dispatchRide(r15);
        clock.advanceMinutes(1);
        Money cancelFee15 = rideSvc.cancelByCustomer(r15);
        check("15. Customer cancels within 2 min -> fee ₹0", cancelFee15.isZero());

        // 16. Wallet ₹50, fare > ₹50 -> InsufficientWalletBalanceException, balance still ₹50
        cus2.updateLocation(ChennaiPlaces.GUINDY);
        Ride r16 = rideSvc.bookRide(cus2, ChennaiPlaces.GUINDY, ChennaiPlaces.TAMBARAM,
                VehicleType.CAB_ECONOMY, 1, PaymentMethod.WALLET);
        rideSvc.dispatchRide(r16);
        clock.setTime(r16.getExpectedArrivalAt());
        rideSvc.captainArrived(r16);
        rideSvc.startRide(r16, r16.revealOtpTo(cus2));
        clock.setTime(r16.getExpectedDropAt());
        rideSvc.completeTripAndBuildReceipt(r16);
        boolean walletThrew = false;
        try {
            rideSvc.payRide(r16, new WalletPayment(cus2));
        } catch (InsufficientWalletBalanceException ex) {
            walletThrew = true;
        }
        check("16. Low wallet throws InsufficientWalletBalanceException & keeps ₹50",
                walletThrew && cus2.getWalletBalance().equals(Money.of(50)));
        // Settle r16 with Cash so books balance
        rideSvc.payRide(r16, new CashPayment());

        // 18. Captain with ₹540 dues on cash ride -> not eligible
        Captain cDues = capSvc.register(new Captain("Dues Cap", "+91 98401 55503", ChennaiPlaces.EGMORE,
                new Auto("TN-09-CC-1001", "RE"), 60.0, 0, 0, Money.of(540), true));
        cDues.goOnline(ChennaiPlaces.EGMORE, clock.now());
        cus1.updateLocation(ChennaiPlaces.EGMORE);
        Ride r18 = rideSvc.bookRide(cus1, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR, VehicleType.AUTO, 1, PaymentMethod.CASH);
        String reason18 = matchSvc.ineligibilityReason(cDues, r18, clock.now());
        check("18. Captain with ₹540 dues is not eligible for cash ride",
                reason18 != null && reason18.contains("blocked for cash"));

        // 21. SmsNotifier.handles(RIDE_STARTED) is false
        check("21. SmsNotifier.handles(RIDE_STARTED) is false", !sms.handles(RideEvent.RIDE_STARTED));

        // 22. Another customer asks for OTP -> IllegalArgumentException
        boolean otpPeekThrew = false;
        try {
            r18.revealOtpTo(cus2);
        } catch (IllegalArgumentException ex) {
            otpPeekThrew = true;
        }
        check("22. Another customer asking for OTP throws IllegalArgumentException", otpPeekThrew);

        // 23. getRideHistory().add(...) -> UnsupportedOperationException
        boolean historyImmutableThrew = false;
        try {
            cus1.getRideHistory().add(r18);
        } catch (UnsupportedOperationException ex) {
            historyImmutableThrew = true;
        }
        check("23. getRideHistory() is unmodifiable (throws UnsupportedOperationException)", historyImmutableThrew);

        // 24. Two Money.of(20) objects -> equals is true
        check("24. Two Money.of(20) objects are equal", Money.of(20).equals(Money.of("20.00")));

        // 25. End of day -> EarningsService.isBalanced() is true
        check("25. EarningsService.isBalanced() is true", earnSvc.isBalanced());

        // Bonus Check 26: OutOfServiceAreaException outside Chennai Metro
        boolean outAreaThrew = false;
        try {
            rideSvc.bookRide(cus1, ChennaiPlaces.EGMORE, ChennaiPlaces.MAHABALIPURAM, VehicleType.CAB_ECONOMY, 1);
        } catch (OutOfServiceAreaException ex) {
            outAreaThrew = true;
        }
        check("26. Booking outside Chennai Metro throws OutOfServiceAreaException", outAreaThrew);

        // Bonus Check 27: Worked Example 3 cash settlement splits to exact paisa
        EarningsService ex3Earn = new EarningsService();
        Captain cEx3 = new Captain("Ex3 Cap", "+91 98401 55599", ChennaiPlaces.EGMORE, auto);
        cEx3.verifyKyc();
        cEx3.goOnline(ChennaiPlaces.EGMORE, t0);
        Ride rEx3 = new Ride(new com.ridehailing.model.ride.RideRequest(
                cus1, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR, VehicleType.AUTO, 1,
                PaymentMethod.CASH, "FIRSTRIDE", t0), 1.2,
                fareService.estimateFare(VehicleType.AUTO, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR, t0, 0, 1),
                new Random(1L));
        rEx3.assignCaptain(cEx3, t0, t0.plusMinutes(2));
        cEx3.acceptRide(rEx3.getId(), t0);
        cEx3.reachPickup(ChennaiPlaces.EGMORE);
        rEx3.markArrived(t0.plusMinutes(2));
        rEx3.start(rEx3.revealOtpTo(cus1), t0.plusMinutes(8), 20);
        rEx3.reachDestination(t0.plusMinutes(28));
        cEx3.finishRide(ChennaiPlaces.T_NAGAR, t0.plusMinutes(28));
        rEx3.attachReceipt(ex2);
        rEx3.complete(PaymentMethod.CASH, t0.plusMinutes(28));
        ex3Earn.recordRideSettlement(rEx3, PaymentMethod.CASH);
        check("27. Worked Example 3 cash dues added == ₹62.38 and books balance",
                cEx3.getDuesOwed().equals(Money.of("62.38")) && ex3Earn.isBalanced());
    }
}
