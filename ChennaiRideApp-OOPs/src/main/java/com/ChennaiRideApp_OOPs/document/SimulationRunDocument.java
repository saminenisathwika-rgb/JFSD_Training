package com.ChennaiRideApp_OOPs.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "simulation_runs")
public class SimulationRunDocument {
    @Id
    private String id;
    private String executedAt;
    private int totalRides;
    private String totalPaidByCustomers;
    private String totalCaptainEarnings;
    private String totalPlatformCommission;
    private String totalGst;
    private String totalCashCollected;
    private String totalDigitalCollected;
    private boolean booksBalanced;

    public SimulationRunDocument() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getExecutedAt() {
        return executedAt;
    }

    public void setExecutedAt(String executedAt) {
        this.executedAt = executedAt;
    }

    public int getTotalRides() {
        return totalRides;
    }

    public void setTotalRides(int totalRides) {
        this.totalRides = totalRides;
    }

    public String getTotalPaidByCustomers() {
        return totalPaidByCustomers;
    }

    public void setTotalPaidByCustomers(String totalPaidByCustomers) {
        this.totalPaidByCustomers = totalPaidByCustomers;
    }

    public String getTotalCaptainEarnings() {
        return totalCaptainEarnings;
    }

    public void setTotalCaptainEarnings(String totalCaptainEarnings) {
        this.totalCaptainEarnings = totalCaptainEarnings;
    }

    public String getTotalPlatformCommission() {
        return totalPlatformCommission;
    }

    public void setTotalPlatformCommission(String totalPlatformCommission) {
        this.totalPlatformCommission = totalPlatformCommission;
    }

    public String getTotalGst() {
        return totalGst;
    }

    public void setTotalGst(String totalGst) {
        this.totalGst = totalGst;
    }

    public String getTotalCashCollected() {
        return totalCashCollected;
    }

    public void setTotalCashCollected(String totalCashCollected) {
        this.totalCashCollected = totalCashCollected;
    }

    public String getTotalDigitalCollected() {
        return totalDigitalCollected;
    }

    public void setTotalDigitalCollected(String totalDigitalCollected) {
        this.totalDigitalCollected = totalDigitalCollected;
    }

    public boolean isBooksBalanced() {
        return booksBalanced;
    }

    public void setBooksBalanced(boolean booksBalanced) {
        this.booksBalanced = booksBalanced;
    }
}
