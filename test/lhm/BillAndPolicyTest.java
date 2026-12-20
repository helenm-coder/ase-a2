package lhm;

import static lhm.Fixtures.TODAY;
import static lhm.Fixtures.assertViolation;
import static lhm.Fixtures.m;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;

import org.junit.Test;

import lhm.data.SimulatedInsurer;
import lhm.model.Bill;
import lhm.model.BillStatus;
import lhm.model.InsurancePolicy;
import lhm.model.PayerType;
import lhm.model.Payment;
import lhm.model.Receipt;
import lhm.model.ServiceType;
import lhm.util.ConstraintViolationException;
import lhm.util.Constraints;
import lhm.util.Constraints.Kind;

/** Unit tests for Bill (BR7, BR12, BR14), Payment, Receipt, InsurancePolicy (BR10) and the Constraints helper. */
public class BillAndPolicyTest {

    private static Bill billWithAllCharges() {
        Bill bill = new Bill("B-1", TODAY);
        bill.addServiceCharge(ServiceType.CONSULTATION, m("150.00"));
        bill.addServiceCharge(ServiceType.MEDICINE, m("45.00"));
        bill.applyRestartFee(m("50.00"));
        bill.addExternalCharges(m("75.00"));
        bill.applySurcharge(m("10.00"));
        return bill;
    }

    private static InsurancePolicy policy(String percentage, String limit) {
        return new InsurancePolicy("POL-1", new SimulatedInsurer("Ins", "020 7946 0999"),
                TODAY.plusYears(1), m(limit), new BigDecimal(percentage));
    }

    /** UT-33 | BR7: total = services + restart + external + surcharge | 150+45+50+75+10 = 330.00 */
    @Test
    public void totalIsTheSumOfAllComponents() {
        Bill bill = billWithAllCharges();
        assertEquals(m("195.00"), bill.getServiceCharges());
        assertEquals(m("320.00"), bill.getSubtotal());
        assertEquals(m("330.00"), bill.getTotalAmount());
    }

    /** UT-34 | Charges are tracked per service type | medicine charge 45.00, operation charge 0.00 */
    @Test
    public void chargesAreTrackedByServiceType() {
        Bill bill = billWithAllCharges();
        assertEquals(m("45.00"), bill.getChargeFor(ServiceType.MEDICINE));
        assertEquals(m("0.00"), bill.getChargeFor(ServiceType.OPERATION));
    }

    /** UT-35 | BR7: negative charge | pre violation */
    @Test
    public void negativeChargeIsRejected() {
        Bill bill = new Bill("B-1", TODAY);
        assertViolation("BR7", Kind.PRE, () -> bill.addServiceCharge(ServiceType.MEDICINE, m("-0.01")));
    }

    /** UT-36 | BR14: payments exceeding the amount due | pre violation */
    @Test
    public void overpaymentIsRejected() {
        Bill bill = new Bill("B-1", TODAY);
        bill.addServiceCharge(ServiceType.CONSULTATION, m("100.00"));
        Payment tooMuch = new Payment("P-1", m("100.01"), TODAY, PayerType.CLIENT);
        assertViolation("BR14", Kind.PRE, () -> bill.recordPayment(tooMuch));
    }

    /** UT-37 | BR14: payment of zero | inv violation */
    @Test
    public void paymentAmountMustBePositive() {
        assertViolation("BR14", Kind.INV, () -> new Payment("P-1", m("0.00"), TODAY, PayerType.CLIENT));
    }

    /** UT-38 | BR12: settle a bill that is only partly paid | pre violation */
    @Test
    public void partlyPaidBillCannotBeSettled() {
        Bill bill = new Bill("B-1", TODAY);
        bill.addServiceCharge(ServiceType.CONSULTATION, m("100.00"));
        bill.recordPayment(new Payment("P-1", m("60.00"), TODAY, PayerType.CLIENT));
        Receipt receipt = new Receipt("R-1", TODAY, m("100.00"));
        assertViolation("BR12", Kind.PRE, () -> bill.settle(receipt));
    }

    /** UT-39 | BR12: settle a fully paid bill | status PAID, one receipt, two payments sum to total */
    @Test
    public void fullyPaidBillIsSettledWithOneReceipt() {
        Bill bill = new Bill("B-1", TODAY);
        bill.addServiceCharge(ServiceType.CONSULTATION, m("100.00"));
        bill.recordPayment(new Payment("P-1", m("80.00"), TODAY, PayerType.INSURER));
        bill.recordPayment(new Payment("P-2", m("20.00"), TODAY, PayerType.CLIENT));
        bill.settle(new Receipt("R-1", TODAY, m("100.00")));
        assertEquals(BillStatus.PAID, bill.getStatus());
        assertNotNull(bill.getReceipt());
        assertEquals(bill.getTotalAmount(), bill.getAmountPaid());
    }

    /** UT-40 | BR12: a paid bill cannot be changed again | pre violation */
    @Test
    public void paidBillIsClosed() {
        Bill bill = new Bill("B-1", TODAY);
        bill.addServiceCharge(ServiceType.CONSULTATION, m("100.00"));
        bill.recordPayment(new Payment("P-1", m("100.00"), TODAY, PayerType.CLIENT));
        bill.settle(new Receipt("R-1", TODAY, m("100.00")));
        assertViolation("BR12", Kind.PRE, () -> bill.applySurcharge(m("1.00")));
    }

    /** UT-41 | BR12: receipt with an amount of zero | inv violation */
    @Test
    public void receiptAmountMustBePositive() {
        assertViolation("BR12", Kind.INV, () -> new Receipt("R-1", TODAY, m("0.00")));
    }

    /** UT-42 | BR10: coverage percentage above 100 | inv violation */
    @Test
    public void coveragePercentageCannotExceedHundred() {
        assertViolation("BR10", Kind.INV, () -> policy("100.01", "1000.00"));
    }

    /** UT-43 | BR10: negative coverage limit | inv violation */
    @Test
    public void coverageLimitCannotBeNegative() {
        assertViolation("BR10", Kind.INV, () -> policy("80", "-1.00"));
    }

    /** UT-44 | Policy validity on its expiry date and the day after | valid, then not valid */
    @Test
    public void policyIsValidThroughItsExpiryDate() {
        InsurancePolicy p = policy("80", "1000.00");
        assertTrue(p.isValid(p.getExpiryDate()));
        assertFalse(p.isValid(p.getExpiryDate().plusDays(1)));
    }

    /** UT-45 | Surcharge rate defaults to zero and can be set per service type | 0 then 0.10 */
    @Test
    public void surchargeRatesPerServiceType() {
        InsurancePolicy p = policy("80", "1000.00");
        assertEquals(0, p.getSurchargeRate(ServiceType.OPERATION).signum());
        p.setSurchargeRate(ServiceType.OPERATION, new BigDecimal("0.10"));
        assertEquals(new BigDecimal("0.10"), p.getSurchargeRate(ServiceType.OPERATION));
    }

    /** UT-46 | BR10: surcharge rate above 1 | inv violation */
    @Test
    public void surchargeRateMustBeAFraction() {
        InsurancePolicy p = policy("80", "1000.00");
        assertViolation("BR10", Kind.INV, () -> p.setSurchargeRate(ServiceType.MEDICINE, new BigDecimal("1.5")));
    }

    /** UT-47 | Constraints helper: pre, post and inv report their own kind and rule id | PRE/POST/INV */
    @Test
    public void constraintHelperReportsKindAndRule() {
        assertViolation("X1", Kind.PRE, () -> Constraints.pre("X1", false, "m"));
        assertViolation("X2", Kind.POST, () -> Constraints.post("X2", false, "m"));
        assertViolation("X3", Kind.INV, () -> Constraints.inv("X3", false, "m"));
        Constraints.pre("X1", true, "never thrown");
    }

    /** UT-48 | Constraint message names the rule, kind and text | "[BR9 PRE] text" */
    @Test
    public void violationMessageIsTraceable() {
        try {
            Constraints.pre("BR9", false, "text");
        } catch (ConstraintViolationException e) {
            assertEquals("[BR9 PRE] text", e.getMessage());
            return;
        }
        throw new AssertionError("expected a violation");
    }
}
