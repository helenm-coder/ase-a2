package lhm.billing;

import java.math.BigDecimal;
import java.time.Clock;

import lhm.model.TreatmentCourse;
import lhm.payment.PaymentProvider;

/** Chooses the refined abstraction that matches the state of a treatment course. */
public final class BillingFactory {

    private BillingFactory() {
        // static factory
    }

    public static TreatmentBilling forCourse(TreatmentCourse course, PaymentProvider provider,
                                             Clock clock, BigDecimal restartFee) {
        boolean restarted = course.isRestarted();
        boolean external = course.hasExternalServices();
        if (restarted && external) {
            return new RestartExternalHospitalBilling(course, provider, clock, restartFee);
        }
        if (restarted) {
            return new RestartBilling(course, provider, clock, restartFee);
        }
        if (external) {
            return new ExternalHospitalBilling(course, provider, clock);
        }
        return new StandardBilling(course, provider, clock);
    }
}
