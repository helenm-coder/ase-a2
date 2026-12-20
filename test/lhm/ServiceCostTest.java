package lhm;

import static lhm.Fixtures.assertViolation;
import static lhm.Fixtures.m;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.Test;

import lhm.model.Consultation;
import lhm.model.Medicine;
import lhm.model.Operation;
import lhm.model.Service;
import lhm.model.ServiceType;
import lhm.util.Constraints.Kind;

/** Unit tests for the Service hierarchy: polymorphic pricing (OOP) and rule BR4. */
public class ServiceCostTest {

    /** UT-01 | Operation with two surgeons | 3000.00 + 2 x 1000.00 = 5000.00 */
    @Test
    public void operationCostIncludesEverySurgeon() {
        Operation op = new Operation("Knee", m("3000.00"), m("1000.00"), List.of("Dr A", "Dr B"));
        assertEquals(m("5000.00"), op.getCost());
        assertEquals(ServiceType.OPERATION, op.getType());
    }

    /** UT-02 | Operation with one surgeon | 1500.00 + 500.00 = 2000.00 */
    @Test
    public void operationWithOneSurgeon() {
        assertEquals(m("2000.00"), Fixtures.operation().getCost());
    }

    /** UT-03 | Consultation 30 min at 5.00 per minute | 150.00 */
    @Test
    public void consultationCostIsRateTimesDuration() {
        assertEquals(m("150.00"), Fixtures.consultation().getCost());
    }

    /** UT-04 | Medicine 3 packs at 15.00 | 45.00 */
    @Test
    public void medicineCostIsPriceTimesQuantity() {
        assertEquals(m("45.00"), Fixtures.medicine().getCost());
    }

    /** UT-05 | External service | cost 300.00, external charge 75.00, flagged external */
    @Test
    public void externalServiceHasSeparateProviderCharge() {
        Service ext = Fixtures.external();
        assertEquals(m("300.00"), ext.getCost());
        assertEquals(m("75.00"), ext.getExternalCharge());
        assertTrue(ext.isExternal());
    }

    /** UT-06 | Internal services | external charge 0.00, not external */
    @Test
    public void internalServicesHaveNoExternalCharge() {
        for (Service s : List.of(Fixtures.consultation(), Fixtures.medicine(), Fixtures.operation())) {
            assertEquals(m("0.00"), s.getExternalCharge());
            assertFalse(s.isExternal());
        }
    }

    /** UT-07 | Polymorphism: summing getCost() over a List of Service | 150 + 45 + 2000 = 2195.00 */
    @Test
    public void polymorphicSumOverServiceList() {
        List<Service> services = List.of(Fixtures.consultation(), Fixtures.medicine(), Fixtures.operation());
        BigDecimal total = m("0.00");
        for (Service s : services) {
            total = total.add(s.getCost());
        }
        assertEquals(m("2195.00"), total);
    }

    /** UT-08 | Rate 0.335 rounds HALF_UP to 0.34 before use | 20 min = 6.80 */
    @Test
    public void ratesAreRoundedHalfUpToTwoDecimals() {
        assertEquals(m("6.80"), new Consultation("Short", 20, m("0.335")).getCost());
    }

    /** UT-09 | BR4: negative theatre fee | inv violation */
    @Test
    public void negativeTheatreFeeIsRejected() {
        assertViolation("BR4", Kind.INV, () -> new Operation("X", m("-1.00"), m("10.00"), List.of("Dr A")));
    }

    /** UT-10 | BR4: operation without a surgeon | inv violation */
    @Test
    public void operationNeedsASurgeon() {
        assertViolation("BR4", Kind.INV, () -> new Operation("X", m("10.00"), m("10.00"), List.of()));
    }

    /** UT-11 | BR4: consultation of zero minutes | inv violation */
    @Test
    public void consultationDurationMustBePositive() {
        assertViolation("BR4", Kind.INV, () -> new Consultation("X", 0, m("5.00")));
    }

    /** UT-12 | BR4: medicine quantity zero | inv violation */
    @Test
    public void medicineQuantityMustBePositive() {
        assertViolation("BR4", Kind.INV, () -> new Medicine("X", "Tablet", "5mg", 0, m("5.00")));
    }

    /** UT-13 | BR1: service without a description | inv violation */
    @Test
    public void serviceNeedsADescription() {
        assertViolation("BR1", Kind.INV, () -> new Consultation(" ", 10, m("5.00")));
    }
}
