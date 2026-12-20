package lhm.payment;

import java.math.BigDecimal;

/** The card processing service that a client payment talks to (external system). */
public interface CardGateway {

    /** Returns true if the card issuer authorises the amount. */
    boolean authorise(String method, String cardDetails, BigDecimal amount);
}
