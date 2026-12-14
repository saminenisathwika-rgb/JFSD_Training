package com.ridehailing.app;

import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.notification.WhatsAppNotifier;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.FareService;
import com.ridehailing.service.MatchingService;
import com.ridehailing.service.PaymentService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;
import com.ridehailing.time.SimulatedClock;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

/**
 * Seeds Chennai customers, captains, vehicles, and wired core services.
 */
public final class ChennaiWorld {
    public final SimulatedClock clock;
    public final Random random;
    public final NotificationLog notificationLog;
    public final CustomerService customerService;
    public final CaptainService captainService;
    public final FareService fareService;
    public final MatchingService matchingService;
    public final EarningsService earningsService;
    public final PaymentService paymentService;
    public final RatingService ratingService;
    public final RideService rideService;

    // Seeded Customers
    public final Customer arun;
    public final Customer divya;
    public final Customer karthik;
    public final Customer meera;

    // Seeded Captains (2 per vehicle type = 8 captains)
    public final Captain bikeCapNearEgmore;
    public final Captain bikeCapNearVelachery;
    public final Captain autoCapNearTNagar;
    public final Captain autoCapNearGuindy;
    public final Captain ecoCapShortTrip;
    public final Captain ecoCapMain;
    public final Captain ecoCapHighDues;
    public final Captain premCapAirport;
    public final Captain premCapKycPending;

    public ChennaiWorld(LocalDateTime startTime, long seed) {
        this.clock = new SimulatedClock(startTime);
        this.random = new Random(seed);
        this.notificationLog = new NotificationLog(clock);

        List<Notifier> notifiers = List.of(
                new PushNotifier(notificationLog),
                new SmsNotifier(notificationLog),
                new WhatsAppNotifier(notificationLog)
        );

        this.customerService = new CustomerService();
        this.captainService = new CaptainService();
        this.fareService = new FareService();
        this.matchingService = new MatchingService(captainService);
        this.earningsService = new EarningsService();
        this.paymentService = new PaymentService(clock, earningsService, notifiers);
        this.ratingService = new RatingService(captainService);
        this.rideService = new RideService(
                clock, captainService, fareService, matchingService, paymentService, notifiers, random);

        // 4 Customers
        arun = customerService.register(new Customer(
                "Arun Kumar", "+91 98401 11111", ChennaiPlaces.EGMORE, "arun@okhdfcbank", Money.of(1500)));
        divya = customerService.register(new Customer(
                "Divya Krishnan", "+91 98401 22222", ChennaiPlaces.T_NAGAR, "divya@okicici", Money.of(800)));
        karthik = customerService.register(new Customer(
                "Karthik Subramanian", "+91 98401 33333", ChennaiPlaces.GUINDY, "karthik@oksbi", Money.of(600)));
        meera = customerService.register(new Customer(
                "Meera Venkat", "+91 98401 44444", ChennaiPlaces.ANNA_NAGAR, "meera@okaxis", Money.of(900)));

        // 9 Captains covering all 4 vehicle types, KYC pending, short-trip preference, high dues, and flagged ratings
        bikeCapNearEgmore = captainService.register(new Captain(
                "Senthil Bike", "+91 98402 10001", ChennaiPlaces.EGMORE,
                new Bike("TN-09-AB-1001", "Hero Splendor", "Black")));
        bikeCapNearVelachery = captainService.register(new Captain(
                "Bala Bike", "+91 98402 10002", ChennaiPlaces.VELACHERY,
                new Bike("TN-09-AB-1002", "Honda Activa", "Blue")));

        // Experienced Auto captain with opening dues ₹480 (will cross ₹500 on next cash ride) and 5 past ratings (avg 3.4 -> flagged)
        autoCapNearTNagar = captainService.register(new Captain(
                "Murugan Auto", "+91 98402 20001", ChennaiPlaces.T_NAGAR,
                new Auto("TN-09-CD-2001", "Bajaj RE", "Yellow"),
                40.0, 5, 17, Money.of(480), true));
        autoCapNearGuindy = captainService.register(new Captain(
                "Ravi Auto", "+91 98402 20002", ChennaiPlaces.GUINDY,
                new Auto("TN-09-CD-2002", "Piaggio Ape", "Yellow")));

        // Short-trip Cab Economy captain (max 12 km) near Egmore
        ecoCapShortTrip = captainService.register(new Captain(
                "Prakash ShortCab", "+91 98402 30001", ChennaiPlaces.CHENNAI_CENTRAL,
                new CabEconomy("TN-09-EF-3001", "Maruti Dzire", "White"), 12.0));
        ecoCapMain = captainService.register(new Captain(
                "Velu Cab", "+91 98402 30002", ChennaiPlaces.T_NAGAR,
                new CabEconomy("TN-09-EF-3002", "Hyundai Aura", "Silver")));
        ecoCapHighDues = captainService.register(new Captain(
                "Suresh DuesCab", "+91 98402 30003", ChennaiPlaces.EGMORE,
                new CabEconomy("TN-09-EF-3003", "Tata Tigor", "White"),
                60.0, 6, 28, Money.of(540), true));

        premCapAirport = captainService.register(new Captain(
                "Vikram Premium", "+91 98402 40001", ChennaiPlaces.CHENNAI_AIRPORT,
                new CabPremium("TN-09-GH-4001", "Toyota Innova", "Pearl White"),
                60.0, 4, 19, Money.ZERO, true));
        premCapKycPending = captainService.register(new Captain(
                "Mani KycPending", "+91 98402 40002", ChennaiPlaces.KOYAMBEDU,
                new CabPremium("TN-09-GH-4002", "Kia Carens", "Grey")));

        // Verify KYC and bring eligible captains online (leave premCapKycPending in KYC_PENDING)
        try {
            captainService.verifyKyc(bikeCapNearEgmore);
            captainService.goOnline(bikeCapNearEgmore, ChennaiPlaces.EGMORE, startTime);

            captainService.verifyKyc(bikeCapNearVelachery);
            captainService.goOnline(bikeCapNearVelachery, ChennaiPlaces.VELACHERY, startTime);

            captainService.goOnline(autoCapNearTNagar, ChennaiPlaces.T_NAGAR, startTime);

            captainService.verifyKyc(autoCapNearGuindy);
            captainService.goOnline(autoCapNearGuindy, ChennaiPlaces.GUINDY, startTime);

            captainService.verifyKyc(ecoCapShortTrip);
            captainService.goOnline(ecoCapShortTrip, ChennaiPlaces.CHENNAI_CENTRAL, startTime);

            captainService.verifyKyc(ecoCapMain);
            captainService.goOnline(ecoCapMain, ChennaiPlaces.T_NAGAR, startTime);

            captainService.goOnline(ecoCapHighDues, ChennaiPlaces.EGMORE, startTime);
            captainService.goOnline(premCapAirport, ChennaiPlaces.CHENNAI_AIRPORT, startTime);
        } catch (CaptainNotEligibleException ex) {
            throw new IllegalStateException("Failed to seed ChennaiWorld captains", ex);
        }
    }
}
