package lhm;

import static lhm.Fixtures.CLOCK;
import static lhm.Fixtures.m;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;

import org.junit.Test;

import lhm.data.SeedData;
import lhm.model.Client;
import lhm.model.CourseStatus;
import lhm.model.ServiceType;
import lhm.model.TreatmentCourse;
import lhm.service.LHMSystem;

/** Tests of the seed (test) data itself, so every other test can rely on it. */
public class SeedDataTest {

    private final LHMSystem system = SeedData.create(CLOCK).getSystem();

    /** ST-01 | Seed data creates three clients with the expected ids and names | C001..C003 */
    @Test
    public void threeClients() {
        assertEquals("Daniel Okafor", system.findClient("C001").getName());
        assertEquals("Priya Raman", system.findClient("C002").getName());
        assertEquals("Marcus Bell", system.findClient("C003").getName());
    }

    /** ST-02 | Seed data creates five treatment courses, all ACTIVE | TC-001..TC-005 */
    @Test
    public void fiveActiveCourses() {
        assertEquals(5, system.listTreatmentCourses().size());
        for (TreatmentCourse course : system.listTreatmentCourses()) {
            assertEquals(CourseStatus.ACTIVE, course.getStatus());
        }
    }

    /** ST-03 | Practitioner estimates recorded at the start | 195.00, 5320.00, 400.00, 2000.00, 400.00 */
    @Test
    public void estimatedCosts() {
        assertEquals(m("195.00"), system.findCourse("TC-001").getEstimatedCost());
        assertEquals(m("5320.00"), system.findCourse("TC-002").getEstimatedCost());
        assertEquals(m("400.00"), system.findCourse("TC-003").getEstimatedCost());
        assertEquals(m("2000.00"), system.findCourse("TC-004").getEstimatedCost());
        assertEquals(m("400.00"), system.findCourse("TC-005").getEstimatedCost());
    }

    /** ST-04 | Restarted and external flags of each course | TC-004, TC-005 restarted; TC-003, TC-005 external */
    @Test
    public void courseFlags() {
        assertFalse(system.findCourse("TC-001").isRestarted());
        assertFalse(system.findCourse("TC-002").isRestarted());
        assertFalse(system.findCourse("TC-003").isRestarted());
        assertTrue(system.findCourse("TC-004").isRestarted());
        assertTrue(system.findCourse("TC-005").isRestarted());
        assertTrue(system.findCourse("TC-003").hasExternalServices());
        assertTrue(system.findCourse("TC-005").hasExternalServices());
        assertFalse(system.findCourse("TC-004").hasExternalServices());
    }

    /** ST-05 | Policies: Priya has a valid policy, Marcus an expired one, Daniel none | validity checked on the fixed date */
    @Test
    public void policies() {
        Client priya = system.findClient("C002");
        Client marcus = system.findClient("C003");
        LocalDate today = LocalDate.of(2026, 12, 8);
        assertTrue(priya.findPolicy("POL-1001").isValid(today));
        assertFalse(marcus.findPolicy("POL-2002").isValid(today));
        assertTrue(system.findClient("C001").getPolicies().isEmpty());
    }

    /** ST-06 | Surcharge rates on the valid policy | operation 0.10, medicine 0.05, consultation 0 */
    @Test
    public void surchargeRates() {
        var policy = system.findClient("C002").findPolicy("POL-1001");
        assertEquals(new java.math.BigDecimal("0.10"), policy.getSurchargeRate(ServiceType.OPERATION));
        assertEquals(new java.math.BigDecimal("0.05"), policy.getSurchargeRate(ServiceType.MEDICINE));
        assertEquals(0, policy.getSurchargeRate(ServiceType.CONSULTATION).signum());
    }

    /** ST-07 | Seed data is repeatable: creating it twice gives the same courses | equal ids and costs */
    @Test
    public void seedIsRepeatable() {
        LHMSystem other = SeedData.create(CLOCK).getSystem();
        for (TreatmentCourse course : system.listTreatmentCourses()) {
            TreatmentCourse twin = other.findCourse(course.getCourseId());
            assertNotNull(twin);
            assertEquals(system.getTreatmentCost(course.getCourseId()), other.getTreatmentCost(course.getCourseId()));
        }
    }
}
