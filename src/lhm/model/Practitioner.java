package lhm.model;

import lhm.util.Constraints;

/**
 * A surgeon, consultant or doctor. The contact practitioner is responsible for
 * estimating the cost of a treatment course (case study requirement).
 */
public class Practitioner extends Person {

    private final String staffId;
    private final String specialism;

    public Practitioner(String staffId, String name, String address, String phone, String specialism) {
        super(name, address, phone);
        Constraints.inv("BR1", staffId != null && !staffId.isBlank(), "A practitioner must have a staff id");
        this.staffId = staffId;
        this.specialism = specialism;
    }

    public String getStaffId() {
        return staffId;
    }

    public String getSpecialism() {
        return specialism;
    }

    /** Estimates the cost of a course from its current services and records it on the course. */
    public void estimateCost(TreatmentCourse course) {
        course.setEstimatedCost(course.calculateCost());
    }
}
