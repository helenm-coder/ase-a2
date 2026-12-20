package lhm.billing;

import java.math.BigDecimal;
import java.time.Clock;

import lhm.model.Bill;
import lhm.model.TreatmentCourse;
import lhm.payment.PaymentProvider;
import lhm.util.Constraints;
import lhm.util.Money;

/** Refined abstraction: adds the fee charged when an existing treatment is re-started. */
public class RestartBilling extends TreatmentBilling {

    private final BigDecimal restartFee;

    public RestartBilling(TreatmentCourse course, PaymentProvider provider, Clock clock, BigDecimal restartFee) {
        super(course, provider, clock);
        // OCL BR6: context RestartBilling inv: self.course.restarted = true and self.restartFee > 0
        Constraints.inv("BR6", course.isRestarted(), "Restart billing needs a restarted course");
        Constraints.inv("BR6", restartFee != null && restartFee.signum() > 0, "The restart fee must be positive");
        this.restartFee = Money.round(restartFee);
    }

    protected BigDecimal getRestartFee() {
        return restartFee;
    }

    @Override
    protected void applyExtraCharges(Bill bill) {
        bill.applyRestartFee(restartFee);
    }
}
