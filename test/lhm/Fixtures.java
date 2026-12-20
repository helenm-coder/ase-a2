package lhm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import lhm.model.Client;
import lhm.model.Consultation;
import lhm.model.ExternalHospitalService;
import lhm.model.Medicine;
import lhm.model.Operation;
import lhm.model.Practitioner;
import lhm.model.TreatmentCourse;
import lhm.util.ConstraintViolationException;
import lhm.util.Constraints;
import lhm.util.Money;

/** Shared test data and assertion helpers. Every test runs against a fixed date. */
public final class Fixtures {

    public static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-08T09:00:00Z"), ZoneOffset.UTC);
    public static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

    private Fixtures() {
        // static helpers only
    }

    public static BigDecimal m(String value) {
        return Money.of(value);
    }

    public static Client client() {
        return new Client("C900", "Test Client", "1 Test Street, London", "020 7946 0900");
    }

    public static Practitioner practitioner() {
        return new Practitioner("S900", "Dr Test", "1 Test Street, London", "020 7946 0901", "General");
    }

    /** 30 minutes x 5.00 = 150.00 */
    public static Consultation consultation() {
        return new Consultation("Consultation", 30, m("5.00"));
    }

    /** 3 packs x 15.00 = 45.00 */
    public static Medicine medicine() {
        return new Medicine("Medicine", "Tablet", "500mg", 3, m("15.00"));
    }

    /** 1500.00 theatre + 1 x 500.00 surgeon = 2000.00 */
    public static Operation operation() {
        return new Operation("Operation", m("1500.00"), m("500.00"), List.of("Dr A"));
    }

    /** LHM price 300.00 plus 75.00 provider charge. */
    public static ExternalHospitalService external() {
        return new ExternalHospitalService("Scan", "St Marlow Hospital", m("300.00"), m("75.00"));
    }

    /** Consultation + medicine: 195.00 */
    public static TreatmentCourse standardCourse() {
        TreatmentCourse course = new TreatmentCourse("TC-900", client(), practitioner(), TODAY, 14, consultation());
        course.addService(medicine());
        return course;
    }

    /** Operation only: 2000.00, cancelled then restarted. */
    public static TreatmentCourse restartedCourse() {
        TreatmentCourse course = new TreatmentCourse("TC-901", client(), practitioner(), TODAY, 14, operation());
        course.cancel();
        course.restart();
        return course;
    }

    /** Consultation + external scan: 400.00 + 75.00 external charge. */
    public static TreatmentCourse externalCourse() {
        TreatmentCourse course = new TreatmentCourse("TC-902", client(), practitioner(), TODAY, 7, consultation());
        course.addService(external());
        return course;
    }

    /** Asserts that the code throws a violation of the given rule and kind. */
    public static void assertViolation(String ruleId, Constraints.Kind kind, Runnable action) {
        try {
            action.run();
        } catch (ConstraintViolationException e) {
            assertEquals("rule id", ruleId, e.getRuleId());
            assertEquals("kind", kind, e.getKind());
            return;
        }
        fail("Expected a violation of " + ruleId + " (" + kind + ") but nothing was thrown");
    }
}
