package lhm.payment;

import java.math.BigDecimal;

import lhm.util.Constraints;
import lhm.util.Money;

/**
 * What a payment provider returns to the billing side of the Bridge. An approved
 * result states how the amount due is split between insurer and client and any
 * surcharge that was added; the billing side then records the payments.
 */
public record PaymentResult(PaymentStatus status, String message,
                            BigDecimal surcharge, BigDecimal insurerShare, BigDecimal clientShare) {

    public PaymentResult {
        Constraints.inv("BR11", status != null, "A result must have a status");
        Constraints.inv("BR11", surcharge != null && insurerShare != null && clientShare != null
                && surcharge.signum() >= 0 && insurerShare.signum() >= 0 && clientShare.signum() >= 0,
                "Amounts in a result must not be negative");
    }

    public static PaymentResult approved(BigDecimal surcharge, BigDecimal insurerShare, BigDecimal clientShare) {
        return new PaymentResult(PaymentStatus.APPROVED, "Approved",
                Money.round(surcharge), Money.round(insurerShare), Money.round(clientShare));
    }

    public static PaymentResult rejected(String message) {
        return new PaymentResult(PaymentStatus.REJECTED, message, Money.ZERO, Money.ZERO, Money.ZERO);
    }

    public static PaymentResult failed(String message) {
        return new PaymentResult(PaymentStatus.FAILED, message, Money.ZERO, Money.ZERO, Money.ZERO);
    }

    public boolean isSuccessful() {
        return status == PaymentStatus.APPROVED;
    }
}
