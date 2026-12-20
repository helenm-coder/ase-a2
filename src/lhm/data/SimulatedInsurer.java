package lhm.data;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import lhm.model.Insurer;
import lhm.model.InsurerUnavailableException;
import lhm.util.Money;

/**
 * Test double for an external insurer system. It knows a set of policy numbers
 * with a remaining cover limit, approves requests within the limit, rejects the
 * rest, and can be switched off to simulate an outage (risk R2).
 */
public class SimulatedInsurer implements Insurer {

    private final String name;
    private final String contactNo;
    private final Map<String, BigDecimal> coverByPolicy = new HashMap<>();
    private boolean available = true;

    public SimulatedInsurer(String name, String contactNo) {
        this.name = name;
        this.contactNo = contactNo;
    }

    public void registerPolicy(String policyNo, BigDecimal coverLimit) {
        coverByPolicy.put(policyNo, Money.round(coverLimit));
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getContactNo() {
        return contactNo;
    }

    @Override
    public boolean confirmCover(String policyNo, BigDecimal amount) {
        if (!available) {
            throw new InsurerUnavailableException(name + " did not respond");
        }
        BigDecimal limit = coverByPolicy.get(policyNo);
        return limit != null && amount.compareTo(limit) <= 0;
    }
}
