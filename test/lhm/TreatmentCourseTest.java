package lhm;

import static lhm.Fixtures.TODAY;
import static lhm.Fixtures.assertViolation;
import static lhm.Fixtures.client;
import static lhm.Fixtures.consultation;
import static lhm.Fixtures.m;
import static lhm.Fixtures.practitioner;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import lhm.model.CourseStatus;
import lhm.model.Person;
import lhm.model.Receptionist;
import lhm.model.TreatmentCourse;
import lhm.util.Constraints.Kind;

/** Unit tests for TreatmentCourse (rules BR2, BR3, BR6) and the Person hierarchy (BR1). */
public class TreatmentCourseTest {

    /** UT-14 | Course cost is the sum of its services | 150.00 + 45.00 = 195.00 */
    @Test
    public void courseCostSumsServices() {
        assertEquals(m("195.00"), Fixtures.standardCourse().calculateCost());
    }

    /** UT-15 | Course with external service | external charges 75.00 and hasExternalServices true */
    @Test
    public void externalChargesAreSummedSeparately() {
        TreatmentCourse course = Fixtures.externalCourse();
        assertEquals(m("75.00"), course.getExternalCharges());
        assertTrue(course.hasExternalServices());
        assertFalse(Fixtures.standardCourse().hasExternalServices());
    }

    /** UT-16 | BR2: course created with no service | inv violation */
    @Test
    public void courseNeedsAtLeastOneService() {
        assertViolation("BR2", Kind.INV, () -> new TreatmentCourse("TC-1", client(), practitioner(), TODAY, 5, null));
    }

    /** UT-17 | BR3: course without a client | inv violation */
    @Test
    public void courseNeedsAClient() {
        assertViolation("BR3", Kind.INV,
                () -> new TreatmentCourse("TC-1", null, practitioner(), TODAY, 5, consultation()));
    }

    /** UT-18 | BR3: course without a contact practitioner | inv violation */
    @Test
    public void courseNeedsAContactPractitioner() {
        assertViolation("BR3", Kind.INV,
                () -> new TreatmentCourse("TC-1", client(), null, TODAY, 5, consultation()));
    }

    /** UT-19 | BR3: planned duration of zero days | inv violation */
    @Test
    public void plannedDurationMustBePositive() {
        assertViolation("BR3", Kind.INV,
                () -> new TreatmentCourse("TC-1", client(), practitioner(), TODAY, 0, consultation()));
    }

    /** UT-20 | BR2: removing the last service | pre violation */
    @Test
    public void lastServiceCannotBeRemoved() {
        TreatmentCourse course = new TreatmentCourse("TC-1", client(), practitioner(), TODAY, 5, consultation());
        assertViolation("BR2", Kind.PRE, () -> course.removeService(course.getServices().get(0)));
    }

    /** UT-21 | Removing one of two services | one service left, cost 150.00 */
    @Test
    public void aServiceCanBeRemovedWhenAnotherRemains() {
        TreatmentCourse course = Fixtures.standardCourse();
        course.removeService(course.getServices().get(1));
        assertEquals(1, course.getServices().size());
        assertEquals(m("150.00"), course.calculateCost());
    }

    /** UT-22 | BR6: cancel an active course | status CANCELLED */
    @Test
    public void activeCourseCanBeCancelled() {
        TreatmentCourse course = Fixtures.standardCourse();
        course.cancel();
        assertEquals(CourseStatus.CANCELLED, course.getStatus());
    }

    /** UT-23 | BR6: cancel a course twice | pre violation */
    @Test
    public void cancelledCourseCannotBeCancelledAgain() {
        TreatmentCourse course = Fixtures.standardCourse();
        course.cancel();
        assertViolation("BR6", Kind.PRE, course::cancel);
    }

    /** UT-24 | BR6: restart a cancelled course | status ACTIVE and restarted flag true */
    @Test
    public void cancelledCourseCanBeRestarted() {
        TreatmentCourse course = Fixtures.restartedCourse();
        assertEquals(CourseStatus.ACTIVE, course.getStatus());
        assertTrue(course.isRestarted());
    }

    /** UT-25 | BR6: restart a course that was never cancelled | pre violation */
    @Test
    public void activeCourseCannotBeRestarted() {
        TreatmentCourse course = Fixtures.standardCourse();
        assertViolation("BR6", Kind.PRE, course::restart);
        assertFalse(course.isRestarted());
    }

    /** UT-26 | BR6: add a service to a cancelled course | pre violation */
    @Test
    public void cancelledCourseCannotChangeServices() {
        TreatmentCourse course = Fixtures.standardCourse();
        course.cancel();
        assertViolation("BR6", Kind.PRE, () -> course.addService(Fixtures.medicine()));
    }

    /** UT-27 | complete() records final cost, end date and PAID status | values stored */
    @Test
    public void completeRecordsFinalCostAndDate() {
        TreatmentCourse course = Fixtures.standardCourse();
        assertNull(course.getFinalCost());
        course.complete(m("195.00"), TODAY);
        assertEquals(CourseStatus.PAID, course.getStatus());
        assertEquals(m("195.00"), course.getFinalCost());
        assertEquals(TODAY, course.getEndDate());
    }

    /** UT-28 | BR3: completion date before the start date | pre violation */
    @Test
    public void completionCannotPrecedeStart() {
        TreatmentCourse course = Fixtures.standardCourse();
        assertViolation("BR3", Kind.PRE, () -> course.complete(m("195.00"), TODAY.minusDays(1)));
    }

    /** UT-29 | Contact practitioner estimates cost | estimated cost equals calculated cost */
    @Test
    public void practitionerEstimatesCost() {
        TreatmentCourse course = Fixtures.standardCourse();
        course.getContactPractitioner().estimateCost(course);
        assertEquals(m("195.00"), course.getEstimatedCost());
    }

    /** UT-30 | BR3: change duration to zero | pre violation */
    @Test
    public void durationChangeMustStayPositive() {
        assertViolation("BR3", Kind.PRE, () -> Fixtures.standardCourse().changeDuration(0));
    }

    /** UT-31 | Inheritance: Client, Practitioner and Receptionist are all Persons | instanceof true */
    @Test
    public void rolesInheritFromPerson() {
        Person receptionist = new Receptionist("R900", "Rita Test", "1 Test Street", "020 7946 0902");
        assertTrue(client() instanceof Person);
        assertTrue(practitioner() instanceof Person);
        assertEquals("Rita Test", receptionist.getName());
        assertEquals("1 Test Street, 020 7946 0902", receptionist.getContactDetails());
    }

    /** UT-32 | BR1: person with a blank name | inv violation */
    @Test
    public void personNeedsAName() {
        assertViolation("BR1", Kind.INV, () -> new Receptionist("R1", " ", "addr", "phone"));
    }
}
