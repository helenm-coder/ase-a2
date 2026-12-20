package lhm.model;

import java.math.BigDecimal;

import lhm.util.Constraints;
import lhm.util.Money;

/**
 * Abstract superclass for every item that can appear in a treatment course.
 * Each subclass supplies its own pricing rule in {@link #getCost()}, which is
 * what makes the cost calculation in {@link TreatmentCourse} polymorphic.
 */
public abstract class Service {

    private final String description;

    protected Service(String description) {
        Constraints.inv("BR1", description != null && !description.isBlank(),
                "A service must have a description");
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    /** The kind of service; used for insurance surcharges. */
    public abstract ServiceType getType();

    /** The price of this service, excluding any external-hospital charge. Never negative (BR4). */
    public abstract BigDecimal getCost();

    /** Extra charge set by an external provider. Zero unless overridden. */
    public BigDecimal getExternalCharge() {
        return Money.ZERO;
    }

    /** True when this service is supplied by another hospital. */
    public boolean isExternal() {
        return false;
    }

    /**
     * Shared validation for subclass constructors.
     * OCL BR4: context Service inv: self.getCost() >= 0
     */
    protected static BigDecimal nonNegative(BigDecimal value, String what) {
        Constraints.inv("BR4", value != null && !Money.isNegative(value), what + " must not be negative");
        return Money.round(value);
    }

    @Override
    public String toString() {
        return getType() + "[" + description + ", " + getCost() + "]";
    }
}
