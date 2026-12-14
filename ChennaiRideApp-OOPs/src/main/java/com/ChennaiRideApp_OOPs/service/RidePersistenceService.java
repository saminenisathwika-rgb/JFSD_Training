package com.ChennaiRideApp_OOPs.service;

import com.ChennaiRideApp_OOPs.document.CaptainDocument;
import com.ChennaiRideApp_OOPs.document.CustomerDocument;
import com.ChennaiRideApp_OOPs.document.RideDocument;
import com.ChennaiRideApp_OOPs.document.SimulationRunDocument;
import com.ChennaiRideApp_OOPs.repository.CaptainMongoRepository;
import com.ChennaiRideApp_OOPs.repository.CustomerMongoRepository;
import com.ChennaiRideApp_OOPs.repository.RideMongoRepository;
import com.ChennaiRideApp_OOPs.repository.SimulationRunMongoRepository;
import com.ridehailing.app.ChennaiWorld;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.payment.CashPayment;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.UpiPayment;
import com.ridehailing.model.payment.WalletPayment;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.TimelineEntry;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.service.FareService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class RidePersistenceService {
    private final CustomerMongoRepository customerRepo;
    private final CaptainMongoRepository captainRepo;
    private final RideMongoRepository rideRepo;
    private final SimulationRunMongoRepository simulationRepo;

    public RidePersistenceService(
            CustomerMongoRepository customerRepo,
            CaptainMongoRepository captainRepo,
            RideMongoRepository rideRepo,
            SimulationRunMongoRepository simulationRepo) {
        this.customerRepo = customerRepo;
        this.captainRepo = captainRepo;
        this.rideRepo = rideRepo;
        this.simulationRepo = simulationRepo;
    }

    public SimulationRunDocument runAndPersistSimulation() {
        ChennaiWorld world = new ChennaiWorld(LocalDateTime.of(2026, 12, 13, 8, 30), 42L);
        executeSimulatedDay(world);

        List<CustomerDocument> customerDocs = new ArrayList<>();
        for (Customer c : world.customerService.getAll()) {
            CustomerDocument doc = new CustomerDocument();
            doc.setId(c.getId());
            doc.setName(c.getName());
            doc.setPhone(c.getPhone());
            doc.setUpiId(c.getUpiId());
            doc.setLocationName(c.getLocation().getName());
            doc.setLatitude(c.getLocation().getLatitude());
            doc.setLongitude(c.getLocation().getLongitude());
            doc.setWalletBalance(c.getWalletBalance().toString());
            doc.setAverageRating(c.getAverageRating());
            doc.setRatingCount(c.getRatingCount());
            doc.setTotalOutstandingFees(c.getTotalOutstandingFees().toString());
            doc.setUsedCoupons(c.getUsedCoupons());
            doc.setRideIds(c.getRideHistory().stream().map(Ride::getId).toList());
            customerDocs.add(doc);
        }

        List<CaptainDocument> captainDocs = new ArrayList<>();
        for (Captain cap : world.captainService.getAll()) {
            CaptainDocument doc = new CaptainDocument();
            doc.setId(cap.getId());
            doc.setName(cap.getName());
            doc.setPhone(cap.getPhone());
            doc.setStatus(cap.getStatus().name());
            doc.setVehicleType(cap.getVehicle().getType().name());
            doc.setRegistrationNumber(cap.getVehicle().getRegistrationNumber());
            doc.setVehicleModel(cap.getVehicle().getModel());
            doc.setVehicleColour(cap.getVehicle().getColour());
            doc.setLocationName(cap.getLocation().getName());
            doc.setLatitude(cap.getLocation().getLatitude());
            doc.setLongitude(cap.getLocation().getLongitude());
            doc.setMaxPreferredTripKm(cap.getMaxPreferredTripKm());
            doc.setDuesOwed(cap.getDuesOwed().toString());
            doc.setBlockedForCash(cap.isBlockedForCash());
            doc.setAverageRating(cap.getAverageRating());
            doc.setRatingCount(cap.getRatingCount());
            doc.setFlagged(cap.isFlagged());
            doc.setAcceptanceRatePercent(cap.getAcceptanceRatePercent());
            captainDocs.add(doc);
        }

        List<RideDocument> rideDocs = new ArrayList<>();
        for (Ride r : world.rideService.getAllRides()) {
            RideDocument doc = new RideDocument();
            doc.setId(r.getId());
            doc.setCustomerId(r.getRequest().getCustomer().getId());
            doc.setCaptainId(r.getCaptain() == null ? null : r.getCaptain().getId());
            doc.setPickupName(r.getRequest().getPickup().getName());
            doc.setDropName(r.getCurrentDrop().getName());
            doc.setVehicleType(r.getRequest().getVehicleType().name());
            doc.setStatus(r.getStatus().name());
            doc.setSurgeMultiplier(r.getSurgeMultiplier());
            doc.setActualDistanceKm(r.actualDistanceKm());
            doc.setTotalFare(r.getReceipt() == null ? null : r.getReceipt().getTotal().toString());
            doc.setPaymentMethod(r.getPaymentMethodUsed() == null ? null : r.getPaymentMethodUsed().name());
            doc.setCancellationReason(r.getCancellationReason() == null ? null : r.getCancellationReason().name());
            doc.setCancellationFee(r.getCancellationFee().toString());
            doc.setTimeline(r.getTimeline().stream().map(TimelineEntry::toString).toList());
            rideDocs.add(doc);
        }

        customerRepo.saveAll(customerDocs);
        captainRepo.saveAll(captainDocs);
        rideRepo.saveAll(rideDocs);

        SimulationRunDocument runDoc = new SimulationRunDocument();
        runDoc.setId("RUN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        runDoc.setExecutedAt(LocalDateTime.now().toString());
        runDoc.setTotalRides(rideDocs.size());
        runDoc.setTotalPaidByCustomers(world.earningsService.getTotalPaidByCustomers().toString());
        runDoc.setTotalCaptainEarnings(world.earningsService.getTotalCaptainEarnings().toString());
        runDoc.setTotalPlatformCommission(world.earningsService.getTotalPlatformCommission().toString());
        runDoc.setTotalGst(world.earningsService.getTotalGst().toString());
        runDoc.setTotalCashCollected(world.earningsService.getTotalCashCollected().toString());
        runDoc.setTotalDigitalCollected(world.earningsService.getTotalDigitalCollected().toString());
        runDoc.setBooksBalanced(world.earningsService.isBalanced());
        return simulationRepo.save(runDoc);
    }

    public List<CustomerDocument> getAllCustomers() {
        return customerRepo.findAll();
    }

    public List<CaptainDocument> getAllCaptains() {
        return captainRepo.findAll();
    }

    public List<RideDocument> getAllRides() {
        return rideRepo.findAll();
    }

    public List<FareEstimate> estimateFares(Location pickup, Location drop, LocalDateTime at) {
        ChennaiWorld world = new ChennaiWorld(at, 42L);
        return world.fareService.estimateAllVehicles(pickup, drop, at, 0, world.captainService);
    }

    private void executeSimulatedDay(ChennaiWorld world) {
        // Delegates to ChennaiRideApp simulation flow on a fresh world instance
        try {
            world.clock.setTime(LocalDateTime.of(2026, 12, 13, 9, 10));
            Ride r = world.rideService.bookRide(
                    world.arun, com.ridehailing.model.common.ChennaiPlaces.EGMORE,
                    com.ridehailing.model.common.ChennaiPlaces.TAMBARAM,
                    VehicleType.CAB_ECONOMY, 2, PaymentMethod.WALLET);
            world.rideService.dispatchRide(r);
            world.clock.setTime(r.getExpectedArrivalAt().plusMinutes(1));
            world.rideService.captainArrived(r);
            world.clock.advanceMinutes(2);
            world.rideService.startRide(r, r.revealOtpTo(world.arun));
            world.clock.setTime(r.getExpectedDropAt().plusMinutes(1));
            world.rideService.completeTripAndBuildReceipt(r);
            world.rideService.payRide(r, new WalletPayment(world.arun));
            world.ratingService.rateCaptain(r, 5);
            world.ratingService.rateCustomer(r, 5);

            // Second sample cash ride for MongoDB seed diversity
            world.clock.setTime(LocalDateTime.of(2026, 12, 13, 23, 30));
            world.meera.updateLocation(com.ridehailing.model.common.ChennaiPlaces.CHENNAI_AIRPORT);
            Ride nightRide = world.rideService.bookRide(
                    world.meera, com.ridehailing.model.common.ChennaiPlaces.CHENNAI_AIRPORT,
                    com.ridehailing.model.common.ChennaiPlaces.ADYAR,
                    VehicleType.CAB_PREMIUM, 2, PaymentMethod.UPI, FareService.COUPON_FIRSTRIDE);
            world.rideService.dispatchRide(nightRide);
            world.clock.setTime(nightRide.getExpectedArrivalAt());
            world.rideService.captainArrived(nightRide);
            world.rideService.startRide(nightRide, nightRide.revealOtpTo(world.meera));
            world.clock.setTime(nightRide.getExpectedDropAt());
            world.rideService.completeTripAndBuildReceipt(nightRide);
            world.rideService.payRide(nightRide, new UpiPayment(world.meera.getUpiId(), world.clock, world.random));
            world.ratingService.rateCaptain(nightRide, 5);
            world.ratingService.rateCustomer(nightRide, 5);

            // Third sample cash ride
            world.clock.setTime(LocalDateTime.of(2026, 12, 13, 18, 0));
            world.divya.updateLocation(com.ridehailing.model.common.ChennaiPlaces.GUINDY);
            Ride autoRide = world.rideService.bookRide(
                    world.divya, com.ridehailing.model.common.ChennaiPlaces.GUINDY,
                    com.ridehailing.model.common.ChennaiPlaces.VELACHERY,
                    VehicleType.AUTO, 2, PaymentMethod.CASH);
            world.rideService.dispatchRide(autoRide);
            world.clock.setTime(autoRide.getExpectedArrivalAt());
            world.rideService.captainArrived(autoRide);
            world.rideService.startRide(autoRide, autoRide.revealOtpTo(world.divya));
            world.clock.setTime(autoRide.getExpectedDropAt());
            world.rideService.completeTripAndBuildReceipt(autoRide);
            world.rideService.payRide(autoRide, new CashPayment());
            world.ratingService.rateCaptain(autoRide, 4);
            world.ratingService.rateCustomer(autoRide, 5);
        } catch (Exception ignored) {
            // Keep simulation persistence resilient even if a rule triggers
        }
    }
}
