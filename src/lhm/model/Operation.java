package lhm.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import lhm.util.Constraints;
import lhm.util.Money;

/** A surgical operation. Cost = theatre fee + one surgeon fee for each surgeon involved. */
public class Operation extends Service {

    private final BigDecimal theatreFee;
    private final BigDecimal surgeonFee;
    private final List<String> surgeons;

    public Operation(String description, BigDecimal theatreFee, BigDecimal surgeonFee, List<String> surgeons) {
        super(description);
        Constraints.inv("BR4", surgeons != null && !surgeons.isEmpty(),
                "An operation needs at least one surgeon");
        this.theatreFee = nonNegative(theatreFee, "Theatre fee");
        this.surgeonFee = nonNegative(surgeonFee, "Surgeon fee");
        this.surgeons = new ArrayList<>(surgeons);
    }

    public List<String> getSurgeons() {
        return Collections.unmodifiableList(surgeons);
    }

    @Override
    public ServiceType getType() {
        return ServiceType.OPERATION;
    }

    @Override
    public BigDecimal getCost() {
        return Money.round(theatreFee.add(surgeonFee.multiply(BigDecimal.valueOf(surgeons.size()))));
    }
}
