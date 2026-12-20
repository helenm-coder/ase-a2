package lhm.billing;

import java.math.BigDecimal;
import java.time.Clock;

import lhm.model.Bill;
import lhm.model.TreatmentCourse;
import lhm.payment.PaymentProvider;
import lhm.util.Constraints;
import lhm.util.Money;

/**
 * Refined abstraction for a course that is both re-started and includes external
 * services. A1 listed the two cases separately; the sequence diagram shows both
 * optional steps can apply to the same bill, so this combination is needed.
 */
public class RestartExternalHospitalBilling extends ExternalHospitalBilling {

    private final BigDecimal restartFee;

    public RestartExternalHospitalBilling(TreatmentCourse course, PaymentProvider provider,
                                          Clock clock, BigDecimal restartFee) {
        super(course, provider, clock);
        Constraints.inv("BR6", course.isRestarted(), "Restart billing needs a restarted course");
        Constraints.inv("BR6", restartFee != null && restartFee.signum() > 0, "The restart fee must be positive");
        this.restartFee = Money.round(restartFee);
    }

    @Override
    protected void applyExtraCharges(Bill bill) {
        super.applyExtraCharges(bill);
        bill.applyRestartFee(restartFee);
    }
}
