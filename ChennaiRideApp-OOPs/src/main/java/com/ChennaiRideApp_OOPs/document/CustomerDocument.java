package com.ChennaiRideApp_OOPs.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;
import java.util.Set;

@Document(collection = "customers")
public class CustomerDocument {
    @Id
    private String id;
    private String name;
    private String phone;
    private String upiId;
    private String locationName;
    private double latitude;
    private double longitude;
    private String walletBalance;
    private double averageRating;
    private int ratingCount;
    private String totalOutstandingFees;
    private Set<String> usedCoupons;
    private List<String> rideIds;

    public CustomerDocument() {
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

    public String getUpiId() {
        return upiId;
    }

    public void setUpiId(String upiId) {
        this.upiId = upiId;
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

    public String getWalletBalance() {
        return walletBalance;
    }

    public void setWalletBalance(String walletBalance) {
        this.walletBalance = walletBalance;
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

    public String getTotalOutstandingFees() {
        return totalOutstandingFees;
    }

    public void setTotalOutstandingFees(String totalOutstandingFees) {
        this.totalOutstandingFees = totalOutstandingFees;
    }

    public Set<String> getUsedCoupons() {
        return usedCoupons;
    }

    public void setUsedCoupons(Set<String> usedCoupons) {
        this.usedCoupons = usedCoupons;
    }

    public List<String> getRideIds() {
        return rideIds;
    }

    public void setRideIds(List<String> rideIds) {
        this.rideIds = rideIds;
    }
}
