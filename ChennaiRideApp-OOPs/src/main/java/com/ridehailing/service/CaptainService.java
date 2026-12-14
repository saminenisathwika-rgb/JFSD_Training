package com.ridehailing.service;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.CaptainStatus;
import com.ridehailing.model.vehicle.VehicleType;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class CaptainService {
    private final Map<String, Captain> captains = new LinkedHashMap<>();

    public Captain register(Captain captain) {
        Objects.requireNonNull(captain, "Captain cannot be null");
        captains.put(captain.getId(), captain);
        return captain;
    }

    public Captain findById(String id) {
        return captains.get(id);
    }

    public Collection<Captain> getAll() {
        return Collections.unmodifiableCollection(captains.values());
    }

    public void verifyKyc(Captain captain) {
        Objects.requireNonNull(captain);
        captain.verifyKyc();
    }

    public void goOnline(Captain captain, Location location, LocalDateTime time) throws CaptainNotEligibleException {
        Objects.requireNonNull(captain);
        captain.goOnline(location, time);
    }

    public void goOffline(Captain captain) throws CaptainBusyException {
        Objects.requireNonNull(captain);
        captain.goOffline();
    }

    public Money settleDues(Captain captain) {
        Objects.requireNonNull(captain);
        return captain.settleDues();
    }

    public int countFreeCaptainsNear(Location pickup, VehicleType type, double radiusKm) {
        int count = 0;
        for (Captain captain : captains.values()) {
            if (captain.getStatus() == CaptainStatus.AVAILABLE
                    && captain.getVehicle().getType() == type
                    && captain.getLocation().isWithinKm(pickup, radiusKm)) {
                count++;
            }
        }
        return count;
    }

    public List<Captain> findAllList() {
        return new ArrayList<>(captains.values());
    }
}
