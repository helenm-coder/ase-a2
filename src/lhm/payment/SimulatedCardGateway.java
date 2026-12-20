package lhm.payment;

import java.math.BigDecimal;

/**
 * Test double for the card gateway. It authorises every payment unless the card
 * details start with "DECLINED", which lets tests and the demo exercise the
 * failed-payment path without a real card processor.
 */
public class SimulatedCardGateway implements CardGateway {

    @Override
    public boolean authorise(String method, String cardDetails, BigDecimal amount) {
        return cardDetails != null && !cardDetails.startsWith("DECLINED");
    }
}
