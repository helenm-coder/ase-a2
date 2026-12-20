package lhm;

import static lhm.Fixtures.CLOCK;
import static lhm.Fixtures.assertViolation;
import static lhm.Fixtures.m;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import lhm.billing.BillingFactory;
import lhm.billing.ExternalHospitalBilling;
import lhm.billing.RestartBilling;
import lhm.billing.RestartExternalHospitalBilling;
import lhm.billing.StandardBilling;
import lhm.billing.TreatmentBilling;
import lhm.model.Bill;
import lhm.model.CourseStatus;
import lhm.model.Receipt;
import lhm.model.TreatmentCourse;
import lhm.payment.ClientPayment;
import lhm.payment.PaymentProvider;
import lhm.payment.PaymentResult;
import lhm.util.Constraints.Kind;

/** Unit tests for the billing (abstraction) side of the Bridge pattern: rules BR5b, BR6, BR8, BR15, BR16. */
public class BillingBridgeTest {

    private static final PaymentProvider PAY_IN_FULL = bill -> PaymentResult.approved(m("0.00"), m("0.00"), bill.getSubtotal());

    /** UT-49 | StandardBilling total for consultation + medicine | 195.00 */
    @Test
    public void standardBillingTotal() {
        assertEquals(m("195.00"), new StandardBilling(Fixtures.standardCourse(), null, CLOCK).calculateTotal());
    }

    /** UT-50 | RestartBilling adds the restart fee | 2000.00 + 50.00 = 2050.00 */
    @Test
    public void restartBillingAddsFee() {
        TreatmentBilling billing = new RestartBilling(Fixtures.restartedCourse(), null, CLOCK, m("50.00"));
        assertEquals(m("2050.00"), billing.calculateTotal());
        assertEquals(m("50.00"), billing.createBill().getRestartFee());
    }

    /** UT-51 | ExternalHospitalBilling adds external charges | 150.00 + 300.00 + 75.00 = 525.00 */
    @Test
    public void externalBillingAddsProviderCharge() {
        TreatmentBilling billing = new ExternalHospitalBilling(Fixtures.externalCourse(), null, CLOCK);
        assertEquals(m("525.00"), billing.calculateTotal());
        assertEquals(m("75.00"), billing.createBill().getExternalCharges());
    }

    /** UT-52 | Restart + external combined | 150.00 + 300.00 + 75.00 + 50.00 = 575.00 */
    @Test
    public void combinedRestartAndExternalBilling() {
        TreatmentCourse course = Fixtures.externalCourse();
        course.cancel();
        course.restart();
        TreatmentBilling billing = new RestartExternalHospitalBilling(course, null, CLOCK, m("50.00"));
        assertEquals(m("575.00"), billing.calculateTotal());
    }

    /** UT-53 | BR6: RestartBilling on a course that was not restarted | inv violation */
    @Test
    public void restartBillingNeedsARestartedCourse() {
        assertViolation("BR6", Kind.INV, () -> new RestartBilling(Fixtures.standardCourse(), null, CLOCK, m("50.00")));
    }

    /** UT-54 | BR6: restart fee of zero | inv violation */
    @Test
    public void restartFeeMustBePositive() {
        assertViolation("BR6", Kind.INV, () -> new RestartBilling(Fixtures.restartedCourse(), null, CLOCK, m("0.00")));
    }

    /** UT-55 | BR8: ExternalHospitalBilling on a course with no external service | inv violation */
    @Test
    public void externalBillingNeedsAnExternalService() {
        assertViolation("BR8", Kind.INV, () -> new ExternalHospitalBilling(Fixtures.standardCourse(), null, CLOCK));
    }

    /** UT-56 | Factory picks the right refined abstraction for all four cases | Standard/Restart/External/Both */
    @Test
    public void factoryChoosesBillingByCourseState() {
        PaymentProvider p = PAY_IN_FULL;
        assertTrue(BillingFactory.forCourse(Fixtures.standardCourse(), p, CLOCK, m("50.00")) instanceof StandardBilling);
        assertTrue(BillingFactory.forCourse(Fixtures.restartedCourse(), p, CLOCK, m("50.00")) instanceof RestartBilling);
        assertTrue(BillingFactory.forCourse(Fixtures.externalCourse(), p, CLOCK, m("50.00")) instanceof ExternalHospitalBilling);
        TreatmentCourse both = Fixtures.externalCourse();
        both.cancel();
        both.restart();
        assertTrue(BillingFactory.forCourse(both, p, CLOCK, m("50.00")) instanceof RestartExternalHospitalBilling);
    }

    /** UT-57 | Bridge: swapping the provider leaves the charging rules unchanged | same total, new provider */
    @Test
    public void providerCanBeSwappedWithoutChangingTheTotal() {
        TreatmentBilling billing = new StandardBilling(Fixtures.standardCourse(), null, CLOCK);
        assertEquals(m("195.00"), billing.calculateTotal());
        ClientPayment card = new ClientPayment("VISA", "VISA 1111");
        billing.setProvider(card);
        assertSame(card, billing.getProvider());
        assertEquals(m("195.00"), billing.calculateTotal());
    }

    /** UT-58 | Bridge: a brand-new provider (a lambda) works with no change to billing | receipt 195.00 */
    @Test
    public void newPaymentProviderNeedsNoBillingChange() {
        TreatmentCourse course = Fixtures.standardCourse();
        Receipt receipt = new StandardBilling(course, PAY_IN_FULL, CLOCK).processPayment();
        assertEquals(m("195.00"), receipt.getAmount());
        assertEquals(CourseStatus.PAID, course.getStatus());
    }

    /** UT-59 | BR16: processPayment with no payment method chosen | pre violation */
    @Test
    public void paymentNeedsAProvider() {
        TreatmentBilling billing = new StandardBilling(Fixtures.standardCourse(), null, CLOCK);
        assertViolation("BR16", Kind.PRE, billing::processPayment);
    }

    /** UT-60 | BR5b: processPayment on a cancelled course | pre violation */
    @Test
    public void cancelledCourseCannotBePaid() {
        TreatmentCourse course = Fixtures.standardCourse();
        course.cancel();
        TreatmentBilling billing = new StandardBilling(course, PAY_IN_FULL, CLOCK);
        assertViolation("BR5b", Kind.PRE, billing::processPayment);
    }

    /** UT-61 | BR15: after payment, final cost equals receipt amount, bill PAID, payments equal total | all hold */
    @Test
    public void postconditionsOfProcessPayment() {
        TreatmentCourse course = Fixtures.standardCourse();
        TreatmentBilling billing = new StandardBilling(course, PAY_IN_FULL, CLOCK);
        Receipt receipt = billing.processPayment();
        Bill bill = billing.getLastBill();
        assertEquals(receipt.getAmount(), course.getFinalCost());
        assertEquals(bill.getTotalAmount(), bill.getAmountPaid());
        assertEquals(receipt, bill.getReceipt());
    }

    /** UT-62 | Bill numbers include the attempt number | B-TC-900-1 then B-TC-900-3 */
    @Test
    public void billNumberCarriesTheAttemptNumber() {
        TreatmentBilling billing = new StandardBilling(Fixtures.standardCourse(), null, CLOCK);
        assertEquals("B-TC-900-1", billing.createBill().getBillNumber());
        billing.setAttemptNumber(3);
        assertEquals("B-TC-900-3", billing.createBill().getBillNumber());
        assertViolation("BR7", Kind.PRE, () -> billing.setAttemptNumber(0));
    }
}
