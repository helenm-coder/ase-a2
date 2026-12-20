package lhm.billing;

import lhm.model.Bill;
import lhm.payment.PaymentResult;

/**
 * Raised when a payment attempt is not approved. It carries the bill and the
 * provider's result so the receptionist can be told why and retry with another
 * payment method (A1 alternative flow "payment rejected").
 */
public class PaymentFailedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient Bill bill;
    private final transient PaymentResult result;

    public PaymentFailedException(Bill bill, PaymentResult result) {
        super("Payment not completed (" + result.status() + "): " + result.message());
        this.bill = bill;
        this.result = result;
    }

    public Bill getBill() {
        return bill;
    }

    public PaymentResult getResult() {
        return result;
    }
}
