package lhm.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import lhm.util.Constraints;

/** A patient of LHM. A client may hold several insurance policies (multiplicity 0..*). */
public class Client extends Person {

    private final String clientId;
    private final List<String> medicalHistory = new ArrayList<>();
    private final List<InsurancePolicy> policies = new ArrayList<>();

    public Client(String clientId, String name, String address, String phone) {
        super(name, address, phone);
        Constraints.inv("BR1", clientId != null && !clientId.isBlank(), "A client must have an id");
        this.clientId = clientId;
    }

    public String getClientId() {
        return clientId;
    }

    public void addMedicalHistory(String entry) {
        medicalHistory.add(entry);
    }

    public List<String> getMedicalHistory() {
        return Collections.unmodifiableList(medicalHistory);
    }

    public void addPolicy(InsurancePolicy policy) {
        Objects.requireNonNull(policy, "A policy must be supplied");
        if (!policies.contains(policy)) {
            policies.add(policy);
        }
    }

    public List<InsurancePolicy> getPolicies() {
        return Collections.unmodifiableList(policies);
    }

    /** Navigation used by OCL BR13: self.policies->exists(p | p.policyNumber = number). */
    public InsurancePolicy findPolicy(String policyNumber) {
        for (InsurancePolicy p : policies) {
            if (p.getPolicyNumber().equals(policyNumber)) {
                return p;
            }
        }
        return null;
    }
}
