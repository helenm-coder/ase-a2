package lhm.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import lhm.util.Constraints;
import lhm.util.Money;

/**
 * The bill for one treatment course. After the Bridge refactoring (A1 Task 4)
 * the Bill is a data record that is calculated by a {@code TreatmentBilling}
 * and settled by a {@code PaymentProvider}; it holds no payment logic itself.
 */
public class Bill {

    private final String billNumber;
    private final LocalDate date;
    private final Map<ServiceType, BigDecimal> chargesByType = new EnumMap<>(ServiceType.class);
    private final List<Payment> payments = new ArrayList<>();

    private BigDecimal serviceCharges = Money.ZERO;
    private BigDecimal restartFee = Money.ZERO;
    private BigDecimal externalCharges = Money.ZERO;
    private BigDecimal surcharge = Money.ZERO;
    private BillStatus status = BillStatus.OPEN;
    private Receipt receipt;

    public Bill(String billNumber, LocalDate date) {
        Constraints.inv("BR7", billNumber != null && !billNumber.isBlank(), "A bill must have a number");
        Constraints.inv("BR7", date != null, "A bill must have a date");
        this.billNumber = billNumber;
        this.date = date;
    }

    public String getBillNumber() {
        return billNumber;
    }

    public LocalDate getDate() {
        return date;
    }

    public BillStatus getStatus() {
        return status;
    }

    public Receipt getReceipt() {
        return receipt;
    }

    public BigDecimal getServiceCharges() {
        return serviceCharges;
    }

    public BigDecimal getRestartFee() {
        return restartFee;
    }

    public BigDecimal getExternalCharges() {
        return externalCharges;
    }

    public BigDecimal getSurcharge() {
        return surcharge;
    }

    /** The service charge for one service type, zero if the course has none of that type. */
    public BigDecimal getChargeFor(ServiceType type) {
        return chargesByType.getOrDefault(type, Money.ZERO);
    }

    /** Charges before any insurance surcharge. Insurance cover is verified against this amount. */
    public BigDecimal getSubtotal() {
        return Money.round(serviceCharges.add(restartFee).add(externalCharges));
    }

    /**
     * OCL BR7: context Bill
     *   inv: self.totalAmount = self.serviceCharges + self.restartFee + self.externalCharges + self.surcharge
     */
    public BigDecimal getTotalAmount() {
        return Money.round(getSubtotal().add(surcharge));
    }

    public BigDecimal getAmountPaid() {
        BigDecimal paid = Money.ZERO;
        for (Payment p : payments) {
            paid = paid.add(p.getAmount());
        }
        return Money.round(paid);
    }

    public List<Payment> getPayments() {
        return Collections.unmodifiableList(payments);
    }

    public void addServiceCharge(ServiceType type, BigDecimal amount) {
        requireOpen();
        Constraints.pre("BR7", amount != null && !Money.isNegative(amount), "A charge must not be negative");
        serviceCharges = Money.round(serviceCharges.add(amount));
        chargesByType.merge(type, Money.round(amount), BigDecimal::add);
    }

    public void applyRestartFee(BigDecimal fee) {
        requireOpen();
        Constraints.pre("BR7", fee != null && !Money.isNegative(fee), "A restart fee must not be negative");
        restartFee = Money.round(fee);
    }

    public void addExternalCharges(BigDecimal charges) {
        requireOpen();
        Constraints.pre("BR7", charges != null && !Money.isNegative(charges),
                "External charges must not be negative");
        externalCharges = Money.round(externalCharges.add(charges));
    }

    public void applySurcharge(BigDecimal amount) {
        requireOpen();
        Constraints.pre("BR7", amount != null && !Money.isNegative(amount), "A surcharge must not be negative");
        surcharge = Money.round(amount);
    }

    /**
     * OCL BR14: context Bill::recordPayment(p: Payment)
     *   pre:  self.payments->collect(amount)->sum() + p.amount <= self.totalAmount
     */
    public void recordPayment(Payment payment) {
        requireOpen();
        Constraints.pre("BR14", payment != null, "A payment must be supplied");
        Constraints.pre("BR14", getAmountPaid().add(payment.getAmount()).compareTo(getTotalAmount()) <= 0,
                "Payments would exceed the amount due");
        payments.add(payment);
    }

    /**
     * Settles the bill with its single receipt.
     * OCL BR12: context Bill::settle(r: Receipt)
     *   pre:  self.payments->collect(amount)->sum() = self.totalAmount
     *   post: self.status = BillStatus::PAID and self.receipt->size() = 1
     */
    public void settle(Receipt newReceipt) {
        requireOpen();
        Constraints.pre("BR12", receipt == null, "A bill can have at most one receipt");
        Constraints.pre("BR12", newReceipt != null, "A receipt must be supplied");
        Constraints.pre("BR12", getAmountPaid().compareTo(getTotalAmount()) == 0,
                "A bill can only be settled when fully paid");
        this.receipt = newReceipt;
        this.status = BillStatus.PAID;
        Constraints.post("BR12", status == BillStatus.PAID && receipt != null, "Bill must be paid with a receipt");
    }

    /** Marks a bill whose payment attempt did not succeed; no receipt exists for it. */
    public void markFailed() {
        requireOpen();
        this.status = BillStatus.FAILED;
    }

    private void requireOpen() {
        Constraints.pre("BR12", status == BillStatus.OPEN, "The bill is no longer open (" + status + ")");
    }

    @Override
    public String toString() {
        return "Bill[" + billNumber + ", total " + getTotalAmount() + ", " + status + "]";
    }
}
