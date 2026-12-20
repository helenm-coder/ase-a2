package lhm.billing;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;

import lhm.model.Bill;
import lhm.model.CourseStatus;
import lhm.model.Payment;
import lhm.model.PayerType;
import lhm.model.Receipt;
import lhm.model.Service;
import lhm.model.TreatmentCourse;
import lhm.payment.PaymentProvider;
import lhm.payment.PaymentResult;
import lhm.util.Constraints;

/**
 * The Abstraction of the Bridge pattern: it decides WHAT is billed and keeps a
 * reference (the "bridge") to a {@link PaymentProvider}, which decides HOW the
 * bill is paid. Subclasses vary the charging rules; providers vary the payment
 * route; neither side knows the other's concrete classes.
 *
 * <p>The cost calculation uses the Template Method pattern: {@link #createBill()}
 * fixes the order of steps and subclasses supply {@link #applyExtraCharges(Bill)}.
 */
public abstract class TreatmentBilling {

    private final TreatmentCourse course;
    private final Clock clock;
    private PaymentProvider provider;
    private Bill lastBill;
    private int attemptNumber = 1;

    protected TreatmentBilling(TreatmentCourse course, PaymentProvider provider, Clock clock) {
        this.course = Objects.requireNonNull(course, "Billing needs a treatment course");
        this.provider = provider;
        this.clock = Objects.requireNonNull(clock, "Billing needs a clock");
    }

    protected TreatmentCourse getCourse() {
        return course;
    }

    public PaymentProvider getProvider() {
        return provider;
    }

    /** Changes the payment route without touching the charging rules (the point of the Bridge). */
    public void setProvider(PaymentProvider provider) {
        this.provider = provider;
    }

    /** Sets which payment attempt this is for the course, so every bill gets a unique number. */
    public void setAttemptNumber(int attemptNumber) {
        Constraints.pre("BR7", attemptNumber >= 1, "The attempt number must be at least 1");
        this.attemptNumber = attemptNumber;
    }

    /** The most recent bill produced by {@link #processPayment()}, successful or not. */
    public Bill getLastBill() {
        return lastBill;
    }

    /** Hook for subclasses: add restart fee and/or external charges to the bill. */
    protected abstract void applyExtraCharges(Bill bill);

    /** Builds a new bill: one charge per service (loop), then the subclass's extra charges (opt). */
    public final Bill createBill() {
        Bill bill = new Bill("B-" + course.getCourseId() + "-" + attemptNumber, LocalDate.now(clock));
        for (Service service : course.getServices()) {
            bill.addServiceCharge(service.getType(), service.getCost());
        }
        applyExtraCharges(bill);
        return bill;
    }

    /** The amount due before any insurance surcharge. */
    public BigDecimal calculateTotal() {
        return createBill().getSubtotal();
    }

    /**
     * Calculates the bill, hands it to the payment provider, and on approval
     * records the payments, issues the receipt and completes the course.
     *
     * <pre>
     * context TreatmentBilling::processPayment(): Receipt
     *   pre BR16: self.provider->notEmpty()
     *   pre BR5b: self.course.status = CourseStatus::ACTIVE
     *   pre BR16: self.calculateTotal() > 0
     *   post BR15: self.course.status = CourseStatus::PAID
     *          and self.course.finalCost = result.amount
     *          and bill.payments->collect(amount)->sum() = bill.totalAmount
     * </pre>
     *
     * @throws PaymentFailedException if the provider does not approve the payment
     */
    public Receipt processPayment() {
        Constraints.pre("BR16", provider != null, "A payment method must be chosen");
        Constraints.pre("BR5b", course.getStatus() == CourseStatus.ACTIVE,
                "Course " + course.getCourseId() + " is " + course.getStatus() + " and cannot be paid for");

        Bill bill = createBill();
        lastBill = bill;
        Constraints.pre("BR16", bill.getSubtotal().signum() > 0, "The amount due must be positive");

        PaymentResult result = provider.pay(bill);
        if (!result.isSuccessful()) {
            bill.markFailed();
            throw new PaymentFailedException(bill, result);
        }

        LocalDate today = bill.getDate();
        bill.applySurcharge(result.surcharge());
        int sequence = 1;
        if (result.insurerShare().signum() > 0) {
            bill.recordPayment(new Payment(paymentId(bill, sequence++), result.insurerShare(), today, PayerType.INSURER));
        }
        if (result.clientShare().signum() > 0) {
            bill.recordPayment(new Payment(paymentId(bill, sequence), result.clientShare(), today, PayerType.CLIENT));
        }

        Receipt receipt = new Receipt("R-" + bill.getBillNumber(), today, bill.getTotalAmount());
        bill.settle(receipt);
        course.complete(bill.getTotalAmount(), today);

        Constraints.post("BR15", course.getStatus() == CourseStatus.PAID, "The course must be marked as paid");
        Constraints.post("BR15", course.getFinalCost().compareTo(receipt.getAmount()) == 0,
                "The final cost must equal the receipt amount");
        Constraints.post("BR15", bill.getAmountPaid().compareTo(bill.getTotalAmount()) == 0,
                "Payments must add up to the total amount");
        return receipt;
    }

    private static String paymentId(Bill bill, int sequence) {
        return "P-" + bill.getBillNumber() + "-" + sequence;
    }
}
