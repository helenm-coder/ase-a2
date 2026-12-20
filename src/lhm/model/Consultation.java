package lhm.model;

import java.math.BigDecimal;

import lhm.util.Constraints;
import lhm.util.Money;

/** A consultation or check-up. Cost = rate per minute x duration in minutes. */
public class Consultation extends Service {

    private final int durationMinutes;
    private final BigDecimal ratePerMinute;

    public Consultation(String description, int durationMinutes, BigDecimal ratePerMinute) {
        super(description);
        Constraints.inv("BR4", durationMinutes > 0, "Consultation duration must be positive");
        this.durationMinutes = durationMinutes;
        this.ratePerMinute = nonNegative(ratePerMinute, "Rate per minute");
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    @Override
    public ServiceType getType() {
        return ServiceType.CONSULTATION;
    }

    @Override
    public BigDecimal getCost() {
        return Money.round(ratePerMinute.multiply(BigDecimal.valueOf(durationMinutes)));
    }
}
