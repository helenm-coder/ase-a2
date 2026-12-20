package lhm.model;

import java.math.BigDecimal;
import java.time.LocalDate;

import lhm.util.Constraints;
import lhm.util.Money;

/**
 * An immutable record of money received against a bill. A bill can be settled
 * by several payments, for example the insurer's share and the client's share.
 */
public final class Payment {

    private final String paymentId;
    private final BigDecimal amount;
    private final LocalDate datePaid;
    private final PayerType payer;

    public Payment(String paymentId, BigDecimal amount, LocalDate datePaid, PayerType payer) {
        // OCL BR14: context Payment inv: self.amount > 0
        Constraints.inv("BR14", paymentId != null && !paymentId.isBlank(), "A payment must have an id");
        Constraints.inv("BR14", amount != null && amount.signum() > 0, "A payment amount must be positive");
        Constraints.inv("BR14", datePaid != null && payer != null, "A payment needs a date and a payer");
        this.paymentId = paymentId;
        this.amount = Money.round(amount);
        this.datePaid = datePaid;
        this.payer = payer;
    }

    public String getPaymentId() {
        return paymentId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getDatePaid() {
        return datePaid;
    }

    public PayerType getPayer() {
        return payer;
    }

    @Override
    public String toString() {
        return "Payment[" + paymentId + ", " + payer + ", " + amount + "]";
    }
}
