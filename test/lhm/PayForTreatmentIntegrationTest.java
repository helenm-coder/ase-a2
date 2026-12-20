package lhm;

import static lhm.Fixtures.CLOCK;
import static lhm.Fixtures.TODAY;
import static lhm.Fixtures.assertViolation;
import static lhm.Fixtures.m;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.time.LocalDate;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import lhm.billing.PaymentFailedException;
import lhm.billing.RestartBilling;
import lhm.billing.TreatmentBilling;
import lhm.data.SeedData;
import lhm.data.SimulatedInsurer;
import lhm.model.Bill;
import lhm.model.BillStatus;
import lhm.model.CourseStatus;
import lhm.model.InsurancePolicy;
import lhm.model.PayerType;
import lhm.model.Payment;
import lhm.model.Receipt;
import lhm.model.TreatmentCourse;
import lhm.payment.ClientPayment;
import lhm.payment.InsurerPayment;
import lhm.payment.PaymentStatus;
import lhm.service.LHMSystem;
import lhm.util.Constraints.Kind;

/**
 * Integration tests: the whole "Pay for Treatment" use case through the LHMSystem facade,
 * using the seed data (see SeedData for the five courses). These follow the A1 main flow
 * and its alternative flows: insurance, direct payment, payment rejected and extra costs.
 */
public class PayForTreatmentIntegrationTest {

    private SeedData seed;
    private LHMSystem system;
    private SimulatedInsurer insurer;

    @Before
    public void setUp() {
        seed = SeedData.create(CLOCK);
        system = seed.getSystem();
        insurer = seed.getInsurer();
    }

    private ClientPayment card() {
        return system.chooseClientPayment("VISA", "VISA ending 4417");
    }

    private Bill lastBill() {
        List<Bill> bills = system.getBills();
        return bills.get(bills.size() - 1);
    }

    /** IT-01 | Main flow, direct payment, standard billing (TC-001) | receipt 195.00, course PAID, one CLIENT payment */
    @Test
    public void clientPaysStandardCourseByCard() {
        Receipt receipt = system.payForTreatment("TC-001", card());
        TreatmentCourse course = system.findCourse("TC-001");
        assertEquals(m("195.00"), receipt.getAmount());
        assertEquals(CourseStatus.PAID, course.getStatus());
        assertEquals(m("195.00"), course.getFinalCost());
        assertEquals(TODAY, course.getEndDate());
        Bill bill = lastBill();
        assertEquals(BillStatus.PAID, bill.getStatus());
        assertEquals(1, bill.getPayments().size());
        assertEquals(PayerType.CLIENT, bill.getPayments().get(0).getPayer());
        assertEquals("B-TC-001-1", bill.getBillNumber());
        assertEquals("R-B-TC-001-1", receipt.getReceiptNo());
    }

    /** IT-02 | Insured payment (TC-002, policy 80%, surcharges 10% operation / 5% medicine) | total 5826.00 = 4660.80 insurer + 1165.20 client */
    @Test
    public void insuredPaymentSplitsBetweenInsurerAndClient() {
        InsurerPayment insured = system.chooseInsurerPayment("TC-002", "POL-1001", "MASTERCARD", "MC ending 0099");
        Receipt receipt = system.payForTreatment("TC-002", insured);
        Bill bill = lastBill();
        assertEquals(m("5320.00"), bill.getSubtotal());
        assertEquals(m("506.00"), bill.getSurcharge());
        assertEquals(m("5826.00"), bill.getTotalAmount());
        assertEquals(m("5826.00"), receipt.getAmount());
        assertEquals(2, bill.getPayments().size());
        Payment insurerPayment = bill.getPayments().get(0);
        Payment clientPayment = bill.getPayments().get(1);
        assertEquals(PayerType.INSURER, insurerPayment.getPayer());
        assertEquals(m("4660.80"), insurerPayment.getAmount());
        assertEquals(PayerType.CLIENT, clientPayment.getPayer());
        assertEquals(m("1165.20"), clientPayment.getAmount());
        assertEquals(CourseStatus.PAID, system.findCourse("TC-002").getStatus());
    }

    /** IT-03 | Insurer system down (risk R2): FAILED, course stays ACTIVE, bill FAILED, no receipt | then retry succeeds with a new bill number */
    @Test
    public void insurerOutageThenRetry() {
        InsurerPayment insured = system.chooseInsurerPayment("TC-002", "POL-1001", "MASTERCARD", "MC ending 0099");
        insurer.setAvailable(false);
        try {
            system.payForTreatment("TC-002", insured);
            fail("expected the payment to fail");
        } catch (PaymentFailedException e) {
            assertEquals(PaymentStatus.FAILED, e.getResult().status());
            assertEquals(BillStatus.FAILED, e.getBill().getStatus());
            assertNull(e.getBill().getReceipt());
        }
        TreatmentCourse course = system.findCourse("TC-002");
        assertEquals(CourseStatus.ACTIVE, course.getStatus());
        assertNull(course.getFinalCost());

        insurer.setAvailable(true);
        Receipt receipt = system.payForTreatment("TC-002", insured);
        assertEquals("B-TC-002-2", lastBill().getBillNumber());
        assertEquals("R-B-TC-002-2", receipt.getReceiptNo());
        assertEquals(CourseStatus.PAID, course.getStatus());
        assertEquals(2, system.getBills().size());
        assertEquals("B-TC-002-1", system.getBills().get(0).getBillNumber());
    }

    /** IT-04 | Insurer rejects the cover (limit 1000.00 < 5320.00) | REJECTED, course stays ACTIVE */
    @Test
    public void insurerRejectsCover() {
        insurer.registerPolicy("POL-1001", m("1000.00"));
        InsurerPayment insured = system.chooseInsurerPayment("TC-002", "POL-1001", "VISA", "VISA ending 1");
        try {
            system.payForTreatment("TC-002", insured);
            fail("expected rejection");
        } catch (PaymentFailedException e) {
            assertEquals(PaymentStatus.REJECTED, e.getResult().status());
        }
        assertEquals(CourseStatus.ACTIVE, system.findCourse("TC-002").getStatus());
    }

    /** IT-05 | BR9: expired policy (POL-2002 expired 2026-06-30) | pre violation, nothing recorded as paid */
    @Test
    public void expiredPolicyIsRefused() {
        InsurerPayment expired = system.chooseInsurerPayment("TC-003", "POL-2002", "VISA", "VISA ending 5521");
        assertViolation("BR9", Kind.PRE, () -> system.payForTreatment("TC-003", expired));
        assertEquals(CourseStatus.ACTIVE, system.findCourse("TC-003").getStatus());
    }

    /** IT-06 | Direct card payment declined | REJECTED, course ACTIVE; retry with a good card pays 2050.00 (TC-004, restart billing) */
    @Test
    public void declinedCardThenRetry() {
        try {
            system.payForTreatment("TC-004", system.chooseClientPayment("VISA", "DECLINED 0000"));
            fail("expected the card to be declined");
        } catch (PaymentFailedException e) {
            assertEquals(PaymentStatus.REJECTED, e.getResult().status());
        }
        assertEquals(CourseStatus.ACTIVE, system.findCourse("TC-004").getStatus());
        Receipt receipt = system.payForTreatment("TC-004", card());
        assertEquals(m("2050.00"), receipt.getAmount());
        assertEquals(m("50.00"), lastBill().getRestartFee());
    }

    /** IT-07 | Extra costs: external service (TC-003) | 100.00 + 300.00 + 75.00 = 475.00 with external charges 75.00 */
    @Test
    public void externalServiceChargesAreBilled() {
        Receipt receipt = system.payForTreatment("TC-003", card());
        assertEquals(m("475.00"), receipt.getAmount());
        assertEquals(m("75.00"), lastBill().getExternalCharges());
    }

    /** IT-08 | Extra costs: restart and external together (TC-005) | 100.00 + 300.00 + 75.00 + 50.00 = 525.00 */
    @Test
    public void restartAndExternalChargesTogether() {
        Receipt receipt = system.payForTreatment("TC-005", card());
        assertEquals(m("525.00"), receipt.getAmount());
        Bill bill = lastBill();
        assertEquals(m("50.00"), bill.getRestartFee());
        assertEquals(m("75.00"), bill.getExternalCharges());
    }

    /** IT-09 | BR5b: paying for the same course twice | pre violation on the second attempt */
    @Test
    public void courseCannotBePaidTwice() {
        system.payForTreatment("TC-001", card());
        assertViolation("BR5b", Kind.PRE, () -> system.payForTreatment("TC-001", card()));
        assertEquals(1, system.getBills().size());
    }

    /** IT-10 | BR5a: unknown course id | pre violation */
    @Test
    public void unknownCourseIsRefused() {
        assertViolation("BR5a", Kind.PRE, () -> system.payForTreatment("TC-999", card()));
    }

    /** IT-11 | BR13: policy that belongs to another client | pre violation */
    @Test
    public void policyMustBelongToTheClient() {
        assertViolation("BR13", Kind.PRE,
                () -> system.chooseInsurerPayment("TC-001", "POL-1001", "VISA", "VISA ending 4417"));
    }

    /** IT-12 | Coverage limit caps the insurer share (limit 1000.00, 80% of 2050.00 = 1640.00) | insurer 1000.00, client 1050.00 */
    @Test
    public void coverageLimitCapsInsurerShare() {
        InsurancePolicy capped = new InsurancePolicy("POL-3003", insurer, LocalDate.of(2027, 12, 31),
                m("1000.00"), new java.math.BigDecimal("80"));
        insurer.registerPolicy("POL-3003", m("20000.00"));
        system.findClient("C001").addPolicy(capped);
        InsurerPayment insured = system.chooseInsurerPayment("TC-004", "POL-3003", "VISA", "VISA ending 4417");
        system.payForTreatment("TC-004", insured);
        Bill bill = lastBill();
        assertEquals(m("1000.00"), bill.getPayments().get(0).getAmount());
        assertEquals(m("1050.00"), bill.getPayments().get(1).getAmount());
        assertEquals(bill.getTotalAmount(), bill.getAmountPaid());
    }

    /** IT-13 | Insured but the client's own share is declined | REJECTED, course ACTIVE, no payment recorded */
    @Test
    public void clientShareDeclined() {
        InsurerPayment insured = system.chooseInsurerPayment("TC-002", "POL-1001", "VISA", "DECLINED 77");
        try {
            system.payForTreatment("TC-002", insured);
            fail("expected the client share to be declined");
        } catch (PaymentFailedException e) {
            assertEquals(PaymentStatus.REJECTED, e.getResult().status());
        }
        assertTrue(lastBill().getPayments().isEmpty());
        assertEquals(CourseStatus.ACTIVE, system.findCourse("TC-002").getStatus());
    }

    /** IT-14 | A cancelled course then restarted through the system is billed with the restart fee | 195.00 + 50.00 = 245.00 */
    @Test
    public void restartThroughTheSystemAddsTheFee() {
        system.cancelTreatment("TC-001");
        assertViolation("BR5b", Kind.PRE, () -> system.payForTreatment("TC-001", card()));
        system.restartTreatment("TC-001");
        assertEquals(m("245.00"), system.getTreatmentCost("TC-001"));
        Receipt receipt = system.payForTreatment("TC-001", card());
        assertEquals(m("245.00"), receipt.getAmount());
    }

    /** IT-15 | getTreatmentCost for all five seed courses | 195.00, 5320.00, 475.00, 2050.00, 525.00 */
    @Test
    public void treatmentCostForEverySeedCourse() {
        assertEquals(m("195.00"), system.getTreatmentCost("TC-001"));
        assertEquals(m("5320.00"), system.getTreatmentCost("TC-002"));
        assertEquals(m("475.00"), system.getTreatmentCost("TC-003"));
        assertEquals(m("2050.00"), system.getTreatmentCost("TC-004"));
        assertEquals(m("525.00"), system.getTreatmentCost("TC-005"));
    }

    /** IT-16 | verifyInsuranceCover: valid, expired, unknown and insurer down | true, false, false, false */
    @Test
    public void insuranceCoverVerification() {
        assertTrue(system.verifyInsuranceCover("POL-1001"));
        assertFalse(system.verifyInsuranceCover("POL-2002"));
        assertFalse(system.verifyInsuranceCover("POL-0000"));
        insurer.setAvailable(false);
        assertFalse(system.verifyInsuranceCover("POL-1001"));
    }

    /** IT-17 | issueReceipt by payment id returns the receipt; unknown id is refused | same receipt / BR14 violation */
    @Test
    public void receiptCanBeIssuedAgain() {
        Receipt receipt = system.payForTreatment("TC-001", card());
        String paymentId = lastBill().getPayments().get(0).getPaymentId();
        assertEquals("P-B-TC-001-1-1", paymentId);
        assertEquals(receipt, system.issueReceipt(paymentId));
        assertViolation("BR14", Kind.PRE, () -> system.issueReceipt("P-NOPE"));
    }

    /** IT-18 | Audit log records successes and failures in order | PAID / NOT PAID / PAID */
    @Test
    public void everyAttemptIsLogged() {
        try {
            system.payForTreatment("TC-004", system.chooseClientPayment("VISA", "DECLINED 0000"));
        } catch (PaymentFailedException expected) {
            // logged below
        }
        system.payForTreatment("TC-004", card());
        system.payForTreatment("TC-001", card());
        List<String> log = system.getAuditLog();
        assertEquals(3, log.size());
        assertTrue(log.get(0).startsWith("NOT PAID TC-004"));
        assertEquals("PAID TC-004 2050.00 receipt R-B-TC-004-2", log.get(1));
        assertEquals("PAID TC-001 195.00 receipt R-B-TC-001-1", log.get(2));
    }

    /** IT-19 | listTreatmentCourses returns all five courses in id order | TC-001 .. TC-005 */
    @Test
    public void siteManagerCanListAllCourses() {
        List<TreatmentCourse> courses = system.listTreatmentCourses();
        assertEquals(5, courses.size());
        for (int i = 0; i < courses.size(); i++) {
            assertEquals("TC-00" + (i + 1), courses.get(i).getCourseId());
        }
    }

    /** IT-20 | The billing object chosen for a restarted course is a RestartBilling | Bridge abstraction check */
    @Test
    public void restartedSeedCourseUsesRestartBilling() {
        TreatmentCourse tc4 = system.findCourse("TC-004");
        TreatmentBilling billing = lhm.billing.BillingFactory.forCourse(tc4, card(), CLOCK, SeedData.RESTART_FEE);
        assertTrue(billing instanceof RestartBilling);
        assertNotNull(billing.getProvider());
    }
}
