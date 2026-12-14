package com.ChennaiRideApp_OOPs.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "captains")
public class CaptainDocument {
    @Id
    private String id;
    private String name;
    private String phone;
    private String status;
    private String vehicleType;
    private String registrationNumber;
    private String vehicleModel;
    private String vehicleColour;
    private String locationName;
    private double latitude;
    private double longitude;
    private double maxPreferredTripKm;
    private String duesOwed;
    private boolean blockedForCash;
    private double averageRating;
    private int ratingCount;
    private boolean flagged;
    private double acceptanceRatePercent;

    public CaptainDocument() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(String vehicleType) {
        this.vehicleType = vehicleType;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public String getVehicleModel() {
        return vehicleModel;
    }

    public void setVehicleModel(String vehicleModel) {
        this.vehicleModel = vehicleModel;
    }

    public String getVehicleColour() {
        return vehicleColour;
    }

    public void setVehicleColour(String vehicleColour) {
        this.vehicleColour = vehicleColour;
    }

    public String getLocationName() {
        return locationName;
    }

    public void setLocationName(String locationName) {
        this.locationName = locationName;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public double getMaxPreferredTripKm() {
        return maxPreferredTripKm;
    }

    public void setMaxPreferredTripKm(double maxPreferredTripKm) {
        this.maxPreferredTripKm = maxPreferredTripKm;
    }

    public String getDuesOwed() {
        return duesOwed;
    }

    public void setDuesOwed(String duesOwed) {
        this.duesOwed = duesOwed;
    }

    public boolean isBlockedForCash() {
        return blockedForCash;
    }

    public void setBlockedForCash(boolean blockedForCash) {
        this.blockedForCash = blockedForCash;
    }

    public double getAverageRating() {
        return averageRating;
    }

    public void setAverageRating(double averageRating) {
        this.averageRating = averageRating;
    }

    public int getRatingCount() {
        return ratingCount;
    }

    public void setRatingCount(int ratingCount) {
        this.ratingCount = ratingCount;
    }

    public boolean isFlagged() {
        return flagged;
    }

    public void setFlagged(boolean flagged) {
        this.flagged = flagged;
    }

    public double getAcceptanceRatePercent() {
        return acceptanceRatePercent;
    }

    public void setAcceptanceRatePercent(double acceptanceRatePercent) {
        this.acceptanceRatePercent = acceptanceRatePercent;
    }
}
