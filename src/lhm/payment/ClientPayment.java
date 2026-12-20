package lhm.payment;

import java.math.BigDecimal;

import lhm.model.Bill;
import lhm.model.BillStatus;
import lhm.util.Constraints;
import lhm.util.Money;

/** Concrete implementor: the client pays directly, for example by card. */
public class ClientPayment implements PaymentProvider {

    private final String method;
    private final String cardDetails;
    private final CardGateway gateway;

    public ClientPayment(String method, String cardDetails) {
        this(method, cardDetails, new SimulatedCardGateway());
    }

    public ClientPayment(String method, String cardDetails, CardGateway gateway) {
        Constraints.inv("BR16", method != null && !method.isBlank(), "A payment method must be named");
        Constraints.inv("BR16", cardDetails != null && !cardDetails.isBlank(), "Card details must be supplied");
        Constraints.inv("BR16", gateway != null, "A card gateway must be supplied");
        this.method = method;
        this.cardDetails = cardDetails;
        this.gateway = gateway;
    }

    public String getMethod() {
        return method;
    }

    /** Asks the card gateway to authorise an amount. Also used for the client's share of an insured bill. */
    public boolean authorise(BigDecimal amount) {
        return gateway.authorise(method, cardDetails, amount);
    }

    @Override
    public PaymentResult pay(Bill bill) {
        Constraints.pre("BR16", bill.getStatus() == BillStatus.OPEN, "The bill must be open");
        Constraints.pre("BR16", bill.getSubtotal().signum() > 0, "The amount due must be positive");
        BigDecimal amount = bill.getSubtotal();
        if (!authorise(amount)) {
            return PaymentResult.rejected("Card payment of " + amount + " was declined");
        }
        return PaymentResult.approved(Money.ZERO, Money.ZERO, amount);
    }
}
