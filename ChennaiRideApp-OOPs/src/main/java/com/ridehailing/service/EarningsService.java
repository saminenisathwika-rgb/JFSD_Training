package com.ridehailing.service;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class EarningsService {
    public static final int COMMISSION_PERCENT = 20;

    public static class DayEarnings {
        private final String captainId;
        private final String captainName;
        private int ridesCompleted;
        private Money rideEarnings = Money.ZERO;
        private Money feeEarnings = Money.ZERO;
        private Money commissionDeducted = Money.ZERO;
        private Money cashCollected = Money.ZERO;
        private Money digitalCollected = Money.ZERO;
        private Money duesAdded = Money.ZERO;

        public DayEarnings(String captainId, String captainName) {
            this.captainId = captainId;
            this.captainName = captainName;
        }

        public String getCaptainId() {
            return captainId;
        }

        public String getCaptainName() {
            return captainName;
        }

        public int getRidesCompleted() {
            return ridesCompleted;
        }

        public Money getRideEarnings() {
            return rideEarnings;
        }

        public Money getFeeEarnings() {
            return feeEarnings;
        }

        public Money getTotalEarnings() {
            return rideEarnings.plus(feeEarnings);
        }

        public Money getCommissionDeducted() {
            return commissionDeducted;
        }

        public Money getCashCollected() {
            return cashCollected;
        }

        public Money getDigitalCollected() {
            return digitalCollected;
        }

        public Money getDuesAdded() {
            return duesAdded;
        }
    }

    private final Map<String, DayEarnings> perCaptain = new LinkedHashMap<>();
    private Money totalPaidByCustomers = Money.ZERO;
    private Money totalCaptainEarnings = Money.ZERO;
    private Money totalPlatformCommission = Money.ZERO;
    private Money totalGst = Money.ZERO;
    private Money totalCashCollected = Money.ZERO;
    private Money totalDigitalCollected = Money.ZERO;

    private DayEarnings entryFor(Captain captain) {
        return perCaptain.computeIfAbsent(captain.getId(),
                id -> new DayEarnings(id, captain.getName()));
    }

    public void recordRideSettlement(Ride ride, PaymentMethod method) {
        FareReceipt receipt = ride.getReceipt();
        Captain rideCaptain = ride.getCaptain();
        DayEarnings captainRecord = entryFor(rideCaptain);

        Money netRideAmount = receipt.getTripFare().minus(receipt.getCouponDiscount());
        Money rideCommission = netRideAmount.percent(COMMISSION_PERCENT);
        Money rideCaptainShare = netRideAmount.minus(rideCommission);

        captainRecord.ridesCompleted++;
        captainRecord.rideEarnings = captainRecord.rideEarnings.plus(rideCaptainShare);
        captainRecord.commissionDeducted = captainRecord.commissionDeducted.plus(rideCommission);

        totalCaptainEarnings = totalCaptainEarnings.plus(rideCaptainShare);
        totalPlatformCommission = totalPlatformCommission.plus(rideCommission);

        for (OutstandingFee fee : receipt.getAppliedFees()) {
            Money feeCommission = fee.getAmount().percent(COMMISSION_PERCENT);
            Money feeCaptainShare = fee.getAmount().minus(feeCommission);
            DayEarnings owedRecord = entryFor(fee.getOwedToCaptain());
            owedRecord.feeEarnings = owedRecord.feeEarnings.plus(feeCaptainShare);
            owedRecord.commissionDeducted = owedRecord.commissionDeducted.plus(feeCommission);

            totalCaptainEarnings = totalCaptainEarnings.plus(feeCaptainShare);
            totalPlatformCommission = totalPlatformCommission.plus(feeCommission);
        }

        Money totalPaid = receipt.getTotal();
        totalGst = totalGst.plus(receipt.getGst());
        totalPaidByCustomers = totalPaidByCustomers.plus(totalPaid);

        if (method == PaymentMethod.CASH) {
            totalCashCollected = totalCashCollected.plus(totalPaid);
            captainRecord.cashCollected = captainRecord.cashCollected.plus(totalPaid);
            Money dues = totalPaid.minus(rideCaptainShare);
            captainRecord.duesAdded = captainRecord.duesAdded.plus(dues);
            rideCaptain.addDues(dues);
        } else {
            totalDigitalCollected = totalDigitalCollected.plus(totalPaid);
            captainRecord.digitalCollected = captainRecord.digitalCollected.plus(totalPaid);
        }
    }

    public Map<String, DayEarnings> getPerCaptainEarnings() {
        return Collections.unmodifiableMap(perCaptain);
    }

    public Money getTotalPaidByCustomers() {
        return totalPaidByCustomers;
    }

    public Money getTotalCaptainEarnings() {
        return totalCaptainEarnings;
    }

    public Money getTotalPlatformCommission() {
        return totalPlatformCommission;
    }

    public Money getTotalGst() {
        return totalGst;
    }

    public Money getTotalCashCollected() {
        return totalCashCollected;
    }

    public Money getTotalDigitalCollected() {
        return totalDigitalCollected;
    }

    public boolean isBalanced() {
        Money allocationSum = totalCaptainEarnings.plus(totalPlatformCommission).plus(totalGst);
        Money collectionSum = totalCashCollected.plus(totalDigitalCollected);
        return totalPaidByCustomers.equals(allocationSum) && totalPaidByCustomers.equals(collectionSum);
    }

    public String formatReport(CaptainService captainService) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== END-OF-DAY EARNINGS REPORT ===\n");
        sb.append(String.format("%-10s %-16s %5s %12s %12s %12s %12s %12s\n",
                "Cap ID", "Name", "Rides", "Ride Earn", "Fee Earn", "Commission", "Cash Coll", "Current Dues"));
        for (Captain c : captainService.getAll()) {
            DayEarnings de = perCaptain.get(c.getId());
            int rides = de == null ? 0 : de.getRidesCompleted();
            Money rideEarn = de == null ? Money.ZERO : de.getRideEarnings();
            Money feeEarn = de == null ? Money.ZERO : de.getFeeEarnings();
            Money comm = de == null ? Money.ZERO : de.getCommissionDeducted();
            Money cash = de == null ? Money.ZERO : de.getCashCollected();
            sb.append(String.format("%-10s %-16s %5d %12s %12s %12s %12s %12s\n",
                    c.getId(), c.getName(), rides, rideEarn, feeEarn, comm, cash, c.getDuesOwed()));
        }
        sb.append("\n--- Platform Totals ---\n");
        sb.append(String.format("Total Paid by Customers : %s\n", totalPaidByCustomers));
        sb.append(String.format("Total Captain Earnings  : %s\n", totalCaptainEarnings));
        sb.append(String.format("Total Platform Comm.    : %s\n", totalPlatformCommission));
        sb.append(String.format("Total GST (Govt.)       : %s\n", totalGst));
        sb.append(String.format("Total Cash Collected    : %s\n", totalCashCollected));
        sb.append(String.format("Total Digital Collected : %s\n", totalDigitalCollected));
        sb.append(String.format("Books balanced          : %s\n", isBalanced() ? "YES" : "NO"));
        return sb.toString();
    }
}
