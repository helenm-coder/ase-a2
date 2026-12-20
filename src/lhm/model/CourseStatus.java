package lhm.model;

/** Life-cycle state of a treatment course. PAID is reached when the course is settled. */
public enum CourseStatus {
    ACTIVE,
    CANCELLED,
    PAID
}
