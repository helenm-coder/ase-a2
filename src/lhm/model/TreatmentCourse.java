package lhm.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import lhm.util.Constraints;
import lhm.util.Money;

/**
 * A course of treatment for one client under one contact practitioner. It owns
 * its services (composition, multiplicity 1..*): a course can never exist with
 * no service, and its services do not outlive it.
 */
public class TreatmentCourse {

    private final String courseId;
    private final Client client;
    private final Practitioner contactPractitioner;
    private final LocalDate startDate;
    private final List<Service> services = new ArrayList<>();

    private int plannedDurationDays;
    private LocalDate endDate;
    private BigDecimal estimatedCost = Money.ZERO;
    private BigDecimal finalCost;
    private CourseStatus status = CourseStatus.ACTIVE;
    private boolean restarted;

    public TreatmentCourse(String courseId, Client client, Practitioner contactPractitioner,
                           LocalDate startDate, int plannedDurationDays, Service firstService) {
        // OCL BR3: context TreatmentCourse
        //   inv: not self.client.oclIsUndefined() and not self.contactPractitioner.oclIsUndefined()
        //        and self.plannedDurationDays > 0
        Constraints.inv("BR3", courseId != null && !courseId.isBlank(), "A course must have an id");
        Constraints.inv("BR3", client != null, "A course must belong to a client");
        Constraints.inv("BR3", contactPractitioner != null, "A course must have a contact practitioner");
        Constraints.inv("BR3", startDate != null, "A course must have a start date");
        Constraints.inv("BR3", plannedDurationDays > 0, "Planned duration must be positive");
        // OCL BR2: context TreatmentCourse inv: self.services->size() >= 1
        Constraints.inv("BR2", firstService != null, "A course must include at least one service");
        this.courseId = courseId;
        this.client = client;
        this.contactPractitioner = contactPractitioner;
        this.startDate = startDate;
        this.plannedDurationDays = plannedDurationDays;
        this.services.add(firstService);
    }

    public String getCourseId() {
        return courseId;
    }

    public Client getClient() {
        return client;
    }

    public Practitioner getContactPractitioner() {
        return contactPractitioner;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public int getPlannedDurationDays() {
        return plannedDurationDays;
    }

    public BigDecimal getEstimatedCost() {
        return estimatedCost;
    }

    public BigDecimal getFinalCost() {
        return finalCost;
    }

    public CourseStatus getStatus() {
        return status;
    }

    public boolean isRestarted() {
        return restarted;
    }

    public List<Service> getServices() {
        return Collections.unmodifiableList(services);
    }

    public void addService(Service service) {
        Constraints.pre("BR6", status == CourseStatus.ACTIVE, "Services can only be added to an active course");
        Constraints.pre("BR2", service != null, "A service must be supplied");
        services.add(service);
    }

    public void removeService(Service service) {
        Constraints.pre("BR6", status == CourseStatus.ACTIVE, "Services can only be removed from an active course");
        // OCL BR2 (post): self.services->size() >= 1 must still hold after removal
        Constraints.pre("BR2", services.size() > 1 || !services.contains(service),
                "The last service of a course cannot be removed");
        services.remove(service);
    }

    /** Sum of the price of every service (polymorphic call to Service.getCost()). */
    public BigDecimal calculateCost() {
        BigDecimal total = Money.ZERO;
        for (Service s : services) {
            total = total.add(s.getCost());
        }
        return Money.round(total);
    }

    /** Sum of the external hospitals' additional charges. */
    public BigDecimal getExternalCharges() {
        BigDecimal total = Money.ZERO;
        for (Service s : services) {
            total = total.add(s.getExternalCharge());
        }
        return Money.round(total);
    }

    public boolean hasExternalServices() {
        for (Service s : services) {
            if (s.isExternal()) {
                return true;
            }
        }
        return false;
    }

    public void setEstimatedCost(BigDecimal estimate) {
        Constraints.pre("BR4", estimate != null && !Money.isNegative(estimate),
                "Estimated cost must not be negative");
        this.estimatedCost = Money.round(estimate);
    }

    public void changeDuration(int days) {
        Constraints.pre("BR3", days > 0, "Planned duration must be positive");
        Constraints.pre("BR6", status == CourseStatus.ACTIVE, "Only an active course can change duration");
        this.plannedDurationDays = days;
    }

    /**
     * OCL BR6: context TreatmentCourse::cancel()
     *   pre:  self.status = CourseStatus::ACTIVE
     *   post: self.status = CourseStatus::CANCELLED
     */
    public void cancel() {
        Constraints.pre("BR6", status == CourseStatus.ACTIVE, "Only an active course can be cancelled");
        status = CourseStatus.CANCELLED;
        Constraints.post("BR6", status == CourseStatus.CANCELLED, "Course must be cancelled");
    }

    /**
     * OCL BR6: context TreatmentCourse::restart()
     *   pre:  self.status = CourseStatus::CANCELLED
     *   post: self.status = CourseStatus::ACTIVE and self.restarted = true
     */
    public void restart() {
        Constraints.pre("BR6", status == CourseStatus.CANCELLED, "Only a cancelled course can be restarted");
        status = CourseStatus.ACTIVE;
        restarted = true;
        Constraints.post("BR6", status == CourseStatus.ACTIVE && restarted,
                "Course must be active and flagged as restarted");
    }

    /**
     * Records the final cost and completion date and marks the course as paid.
     * OCL BR15 (post of payment): self.status = CourseStatus::PAID and self.finalCost = bill.totalAmount
     */
    public void complete(BigDecimal finalCostAmount, LocalDate completionDate) {
        Constraints.pre("BR6", status == CourseStatus.ACTIVE, "Only an active course can be completed");
        Constraints.pre("BR4", finalCostAmount != null && !Money.isNegative(finalCostAmount),
                "Final cost must not be negative");
        Constraints.pre("BR3", completionDate != null && !completionDate.isBefore(startDate),
                "Completion date must not be before the start date");
        this.finalCost = Money.round(finalCostAmount);
        this.endDate = completionDate;
        this.status = CourseStatus.PAID;
    }

    @Override
    public String toString() {
        return "Course[" + courseId + ", " + client.getName() + ", " + status + "]";
    }
}
