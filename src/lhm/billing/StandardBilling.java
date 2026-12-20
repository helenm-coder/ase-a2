package lhm.billing;

import java.time.Clock;

import lhm.model.Bill;
import lhm.model.TreatmentCourse;
import lhm.payment.PaymentProvider;

/** Refined abstraction: the normal charge, the sum of the services, with no extras. */
public class StandardBilling extends TreatmentBilling {

    public StandardBilling(TreatmentCourse course, PaymentProvider provider, Clock clock) {
        super(course, provider, clock);
    }

    @Override
    protected void applyExtraCharges(Bill bill) {
        // no extra charges for a standard course
    }
}
