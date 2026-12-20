package lhm;

import static lhm.Fixtures.TODAY;
import static lhm.Fixtures.assertViolation;
import static lhm.Fixtures.m;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;

import org.junit.Test;

import lhm.data.SimulatedInsurer;
import lhm.model.Bill;
import lhm.model.InsurancePolicy;
import lhm.model.ServiceType;
import lhm.payment.ClientPayment;
import lhm.payment.InsurerPayment;
import lhm.payment.PaymentResult;
import lhm.payment.PaymentStatus;
import lhm.util.Constraints.Kind;

/** Unit tests for the implementor side of the Bridge: ClientPayment, InsurerPayment, PaymentResult (BR7, BR11, BR16). */
public class PaymentProviderTest {

    private static Bill operationAndMedicineBill() {
        Bill bill = new Bill("B-1", TODAY);
        bill.addServiceCharge(ServiceType.OPERATION, m("5000.00"));
        bill.addServiceCharge(ServiceType.MEDICINE, m("120.00"));
        return bill;
    }

    private static InsurerPayment insurerPayment(SimulatedInsurer insurer, String coverageLimit) {
        InsurancePolicy policy = new InsurancePolicy("POL-9", insurer, TODAY.plusYears(1),
                m(coverageLimit), new BigDecimal("80"));
        policy.setSurchargeRate(ServiceType.OPERATION, new BigDecimal("0.10"));
        policy.setSurchargeRate(ServiceType.MEDICINE, new BigDecimal("0.05"));
        return new InsurerPayment(policy, new ClientPayment("VISA", "VISA 1111"));
    }

    private static SimulatedInsurer insurerWithPolicy(String coverLimit) {
        SimulatedInsurer insurer = new SimulatedInsurer("Test Insurer", "020 7946 0999");
        insurer.registerPolicy("POL-9", m(coverLimit));
        return insurer;
    }

    /** UT-63 | ClientPayment approves a good card | APPROVED, client share = subtotal, no insurer share, no surcharge */
    @Test
    public void clientPaymentApproved() {
        Bill bill = operationAndMedicineBill();
        PaymentResult result = new ClientPayment("VISA", "VISA 1111").pay(bill);
        assertEquals(PaymentStatus.APPROVED, result.status());
        assertEquals(m("5120.00"), result.clientShare());
        assertEquals(m("0.00"), result.insurerShare());
        assertEquals(m("0.00"), result.surcharge());
    }

    /** UT-64 | ClientPayment with a declined card | REJECTED and not successful */
    @Test
    public void clientPaymentDeclined() {
        PaymentResult result = new ClientPayment("VISA", "DECLINED 1").pay(operationAndMedicineBill());
        assertEquals(PaymentStatus.REJECTED, result.status());
        assertFalse(result.isSuccessful());
    }

    /** UT-65 | BR16: paying a bill with nothing due | pre violation */
    @Test
    public void emptyBillCannotBePaid() {
        Bill empty = new Bill("B-1", TODAY);
        assertViolation("BR16", Kind.PRE, () -> new ClientPayment("VISA", "VISA 1111").pay(empty));
    }

    /** UT-66 | InsurerPayment split: 5120.00 + 506.00 surcharge = 5626.00 | insurer 80% = 4500.80, client 1125.20 */
    @Test
    public void insurerPaymentSplit() {
        PaymentResult result = insurerPayment(insurerWithPolicy("20000.00"), "20000.00").pay(operationAndMedicineBill());
        assertEquals(PaymentStatus.APPROVED, result.status());
        assertEquals(m("506.00"), result.surcharge());
        assertEquals(m("4500.80"), result.insurerShare());
        assertEquals(m("1125.20"), result.clientShare());
        assertEquals(m("5626.00"), result.insurerShare().add(result.clientShare()));
    }

    /** UT-67 | applySurcharge: 10% of 5000.00 on an operation, 0 on a consultation | 500.00 and 0.00 */
    @Test
    public void surchargeDependsOnServiceType() {
        InsurerPayment payment = insurerPayment(insurerWithPolicy("20000.00"), "20000.00");
        assertEquals(m("500.00"), payment.applySurcharge(ServiceType.OPERATION, m("5000.00")));
        assertEquals(m("0.00"), payment.applySurcharge(ServiceType.CONSULTATION, m("5000.00")));
    }

    /** UT-68 | verifyCover against the insurer's limit | true within limit, false above it */
    @Test
    public void coverVerification() {
        InsurerPayment payment = insurerPayment(insurerWithPolicy("1000.00"), "20000.00");
        assertTrue(payment.verifyCover(m("1000.00")));
        assertFalse(payment.verifyCover(m("1000.01")));
    }

    /** UT-69 | Insurer unreachable | FAILED result instead of an exception reaching the caller */
    @Test
    public void insurerOutageGivesFailedResult() {
        SimulatedInsurer insurer = insurerWithPolicy("20000.00");
        insurer.setAvailable(false);
        PaymentResult result = insurerPayment(insurer, "20000.00").pay(operationAndMedicineBill());
        assertEquals(PaymentStatus.FAILED, result.status());
        assertTrue(result.message().contains("Insurer unavailable"));
    }

    /** UT-70 | BR16: client payment with a blank method | inv violation */
    @Test
    public void clientPaymentNeedsAMethod() {
        assertViolation("BR16", Kind.INV, () -> new ClientPayment(" ", "VISA 1111"));
    }

    /** UT-71 | BR16: insurer payment without a policy | inv violation */
    @Test
    public void insurerPaymentNeedsAPolicy() {
        assertViolation("BR16", Kind.INV, () -> new InsurerPayment(null, new ClientPayment("VISA", "VISA 1111")));
    }

    /** UT-72 | BR11: a result with a negative amount | inv violation */
    @Test
    public void resultAmountsCannotBeNegative() {
        assertViolation("BR11", Kind.INV,
                () -> new PaymentResult(PaymentStatus.APPROVED, "x", m("-1.00"), m("0.00"), m("0.00")));
    }

    /** UT-73 | BR7: bill with a blank number | inv violation */
    @Test
    public void billNeedsANumber() {
        assertViolation("BR7", Kind.INV, () -> new Bill(" ", TODAY));
    }

    /** UT-74 | Only APPROVED counts as successful | approved true, rejected false, failed false */
    @Test
    public void onlyApprovedIsSuccessful() {
        assertTrue(PaymentResult.approved(m("0"), m("0"), m("1")).isSuccessful());
        assertFalse(PaymentResult.rejected("no").isSuccessful());
        assertFalse(PaymentResult.failed("down").isSuccessful());
    }
}
