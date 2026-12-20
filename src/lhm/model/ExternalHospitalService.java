package lhm.model;

import java.math.BigDecimal;

import lhm.util.Constraints;

/**
 * A service supplied by another hospital. LHM's own price is {@link #getCost()};
 * the other hospital's additional charge is {@link #getExternalCharge()}, which
 * the billing layer adds separately (case study: "additional charges set by the
 * medical service providers").
 */
public class ExternalHospitalService extends Service {

    private final String hospitalName;
    private final BigDecimal serviceCost;
    private final BigDecimal providerCharge;

    public ExternalHospitalService(String description, String hospitalName,
                                   BigDecimal serviceCost, BigDecimal providerCharge) {
        super(description);
        Constraints.inv("BR1", hospitalName != null && !hospitalName.isBlank(),
                "An external service must name the hospital that provides it");
        this.hospitalName = hospitalName;
        this.serviceCost = nonNegative(serviceCost, "Service cost");
        this.providerCharge = nonNegative(providerCharge, "Provider charge");
    }

    public String getHospitalName() {
        return hospitalName;
    }

    @Override
    public ServiceType getType() {
        return ServiceType.EXTERNAL_HOSPITAL;
    }

    @Override
    public BigDecimal getCost() {
        return serviceCost;
    }

    @Override
    public BigDecimal getExternalCharge() {
        return providerCharge;
    }

    @Override
    public boolean isExternal() {
        return true;
    }
}
