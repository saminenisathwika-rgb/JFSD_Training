package com.ChennaiRideApp_OOPs.controller;

import com.ChennaiRideApp_OOPs.document.CaptainDocument;
import com.ChennaiRideApp_OOPs.document.CustomerDocument;
import com.ChennaiRideApp_OOPs.document.RideDocument;
import com.ChennaiRideApp_OOPs.document.SimulationRunDocument;
import com.ChennaiRideApp_OOPs.service.RidePersistenceService;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.ride.FareEstimate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class RideHailingApiController {
    private static final Map<String, Location> PLACES = Map.ofEntries(
            Map.entry("EGMORE", ChennaiPlaces.EGMORE),
            Map.entry("T_NAGAR", ChennaiPlaces.T_NAGAR),
            Map.entry("CHENNAI_CENTRAL", ChennaiPlaces.CHENNAI_CENTRAL),
            Map.entry("KOYAMBEDU", ChennaiPlaces.KOYAMBEDU),
            Map.entry("CHENNAI_AIRPORT", ChennaiPlaces.CHENNAI_AIRPORT),
            Map.entry("TAMBARAM", ChennaiPlaces.TAMBARAM),
            Map.entry("CHROMEPET", ChennaiPlaces.CHROMEPET),
            Map.entry("PERUNGUDI", ChennaiPlaces.PERUNGUDI),
            Map.entry("SHOLINGANALLUR", ChennaiPlaces.SHOLINGANALLUR),
            Map.entry("GUINDY", ChennaiPlaces.GUINDY),
            Map.entry("ADYAR", ChennaiPlaces.ADYAR),
            Map.entry("ANNA_NAGAR", ChennaiPlaces.ANNA_NAGAR),
            Map.entry("VELACHERY", ChennaiPlaces.VELACHERY),
            Map.entry("MYLAPORE", ChennaiPlaces.MYLAPORE)
    );

    private final RidePersistenceService persistenceService;

    public RideHailingApiController(RidePersistenceService persistenceService) {
        this.persistenceService = persistenceService;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "application", "ChennaiRideApp-OOPs",
                "status", "UP",
                "database", "mongodb (chennai_ride_app)"
        );
    }

    @PostMapping("/simulation/run")
    public SimulationRunDocument runSimulation() {
        return persistenceService.runAndPersistSimulation();
    }

    @GetMapping("/customers")
    public List<CustomerDocument> customers() {
        return persistenceService.getAllCustomers();
    }

    @GetMapping("/captains")
    public List<CaptainDocument> captains() {
        return persistenceService.getAllCaptains();
    }

    @GetMapping("/rides")
    public List<RideDocument> rides() {
        return persistenceService.getAllRides();
    }

    @GetMapping("/estimates")
    public List<FareEstimate> estimates(
            @RequestParam(defaultValue = "EGMORE") String pickup,
            @RequestParam(defaultValue = "TAMBARAM") String drop) {
        Location p = PLACES.getOrDefault(pickup.toUpperCase(), ChennaiPlaces.EGMORE);
        Location d = PLACES.getOrDefault(drop.toUpperCase(), ChennaiPlaces.TAMBARAM);
        return persistenceService.estimateFares(p, d, LocalDateTime.of(2026, 12, 13, 9, 10));
    }
}
