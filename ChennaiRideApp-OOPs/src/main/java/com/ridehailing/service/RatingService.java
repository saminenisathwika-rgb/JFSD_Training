package com.ridehailing.service;

import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public class RatingService {
    private final CaptainService captainService;

    public RatingService(CaptainService captainService) {
        this.captainService = Objects.requireNonNull(captainService, "CaptainService cannot be null");
    }

    public void rateCaptain(Ride ride, int stars) throws InvalidRideStatusException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        ride.markCaptainRated();
        ride.getCaptain().receiveRating(stars);
    }

    public void rateCustomer(Ride ride, int stars) throws InvalidRideStatusException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        ride.markCustomerRated();
        ride.getRequest().getCustomer().receiveRating(stars);
    }

    public List<Captain> leaderboard() {
        List<Captain> sorted = new ArrayList<>(captainService.getAll());
        Comparator<Captain> byRatingDescThenCountDesc = new Comparator<Captain>() {
            @Override
            public int compare(Captain a, Captain b) {
                int avgCmp = Double.compare(b.getAverageRating(), a.getAverageRating());
                if (avgCmp != 0) {
                    return avgCmp;
                }
                int countCmp = Integer.compare(b.getRatingCount(), a.getRatingCount());
                if (countCmp != 0) {
                    return countCmp;
                }
                return a.getId().compareTo(b.getId());
            }
        };
        sorted.sort(byRatingDescThenCountDesc);
        return sorted;
    }

    public List<Captain> flaggedCaptains() {
        List<Captain> flagged = new ArrayList<>();
        for (Captain captain : captainService.getAll()) {
            if (captain.isFlagged()) {
                flagged.add(captain);
            }
        }
        return flagged;
    }
}
