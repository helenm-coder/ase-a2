package lhm.model;

import java.math.BigDecimal;

/**
 * The InsurerInterface from the A1 component model. The insurer is an external
 * system, so LHM only depends on this interface, never on a concrete insurer.
 */
public interface Insurer {

    String getName();

    String getContactNo();

    /**
     * Asks the insurer whether the policy exists and has enough cover for the amount.
     *
     * @throws InsurerUnavailableException if the insurer cannot be reached
     */
    boolean confirmCover(String policyNo, BigDecimal amount);
}
