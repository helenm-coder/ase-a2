package lhm.billing;

import java.time.Clock;

import lhm.model.Bill;
import lhm.model.TreatmentCourse;
import lhm.payment.PaymentProvider;
import lhm.util.Constraints;

/** Refined abstraction: adds the other hospitals' charges for externally supplied services. */
public class ExternalHospitalBilling extends TreatmentBilling {

    public ExternalHospitalBilling(TreatmentCourse course, PaymentProvider provider, Clock clock) {
        super(course, provider, clock);
        // OCL BR8: context ExternalHospitalBilling
        //   inv: self.course.services->exists(s | s.oclIsKindOf(ExternalHospitalService))
        Constraints.inv("BR8", course.hasExternalServices(),
                "External hospital billing needs at least one external service");
    }

    @Override
    protected void applyExtraCharges(Bill bill) {
        bill.addExternalCharges(getCourse().getExternalCharges());
    }
}
