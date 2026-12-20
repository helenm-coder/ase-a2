package lhm.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

import lhm.util.Constraints;
import lhm.util.Money;

/**
 * An insurance policy held by a client and issued by exactly one insurer.
 * The insurer pays {@code coveragePercentage} of the amount due, up to
 * {@code coverageLimit}; the client pays the remainder (A1 assumption 7).
 */
public class InsurancePolicy {

    private final String policyNumber;
    private final Insurer insurer;
    private final LocalDate expiryDate;
    private final BigDecimal coverageLimit;
    private final BigDecimal coveragePercentage;
    private final Map<ServiceType, BigDecimal> surchargeRates = new EnumMap<>(ServiceType.class);

    public InsurancePolicy(String policyNumber, Insurer insurer, LocalDate expiryDate,
                           BigDecimal coverageLimit, BigDecimal coveragePercentage) {
        // OCL BR10: context InsurancePolicy
        //   inv: self.coverageLimit >= 0 and self.coveragePercentage >= 0 and self.coveragePercentage <= 100
        Constraints.inv("BR10", policyNumber != null && !policyNumber.isBlank(),
                "A policy must have a policy number");
        Constraints.inv("BR10", insurer != null, "A policy must be issued by an insurer");
        Constraints.inv("BR10", expiryDate != null, "A policy must have an expiry date");
        Constraints.inv("BR10", coverageLimit != null && coverageLimit.signum() >= 0,
                "Coverage limit must not be negative");
        Constraints.inv("BR10", coveragePercentage != null && coveragePercentage.signum() >= 0
                && coveragePercentage.compareTo(new BigDecimal("100")) <= 0,
                "Coverage percentage must be between 0 and 100");
        this.policyNumber = policyNumber;
        this.insurer = insurer;
        this.expiryDate = expiryDate;
        this.coverageLimit = Money.round(coverageLimit);
        this.coveragePercentage = coveragePercentage;
    }

    public String getPolicyNumber() {
        return policyNumber;
    }

    public Insurer getInsurer() {
        return insurer;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public BigDecimal getCoverageLimit() {
        return coverageLimit;
    }

    public BigDecimal getCoveragePercentage() {
        return coveragePercentage;
    }

    /** A policy is valid on the given date if it has not yet expired. */
    public boolean isValid(LocalDate date) {
        return !expiryDate.isBefore(date);
    }

    /** Sets the surcharge for a service type as a fraction, e.g. 0.10 for 10%. */
    public void setSurchargeRate(ServiceType type, BigDecimal rate) {
        Constraints.inv("BR10", rate != null && rate.signum() >= 0 && rate.compareTo(BigDecimal.ONE) <= 0,
                "Surcharge rate must be between 0 and 1");
        surchargeRates.put(type, rate);
    }

    /** The surcharge rate for a service type (zero when the policy sets none). */
    public BigDecimal getSurchargeRate(ServiceType type) {
        return surchargeRates.getOrDefault(type, BigDecimal.ZERO);
    }

    @Override
    public String toString() {
        return "Policy[" + policyNumber + ", expires " + expiryDate + "]";
    }
}
