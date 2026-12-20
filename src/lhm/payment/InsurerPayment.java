package lhm.payment;

import java.math.BigDecimal;

import lhm.model.Bill;
import lhm.model.BillStatus;
import lhm.model.InsurancePolicy;
import lhm.model.InsurerUnavailableException;
import lhm.model.ServiceType;
import lhm.util.Constraints;
import lhm.util.Money;

/**
 * Concrete implementor: the insurer pays its share, the client pays the rest.
 * Order of work follows the A1 sequence diagram: verify cover, apply the
 * surcharge, then take the payments.
 */
public class InsurerPayment implements PaymentProvider {

    private final InsurancePolicy policy;
    private final ClientPayment clientShareProvider;

    public InsurerPayment(InsurancePolicy policy, ClientPayment clientShareProvider) {
        Constraints.inv("BR16", policy != null, "An insurer payment needs a policy");
        Constraints.inv("BR16", clientShareProvider != null,
                "The client's share needs a client payment method");
        this.policy = policy;
        this.clientShareProvider = clientShareProvider;
    }

    public InsurancePolicy getPolicy() {
        return policy;
    }

    /** Asks the external insurer whether the policy covers the amount. */
    public boolean verifyCover(BigDecimal amount) {
        return policy.getInsurer().confirmCover(policy.getPolicyNumber(), amount);
    }

    /** The insurer's surcharge for the given service type and charge. */
    public BigDecimal applySurcharge(ServiceType type, BigDecimal amount) {
        return Money.round(amount.multiply(policy.getSurchargeRate(type)));
    }

    @Override
    public PaymentResult pay(Bill bill) {
        Constraints.pre("BR16", bill.getStatus() == BillStatus.OPEN, "The bill must be open");
        Constraints.pre("BR16", bill.getSubtotal().signum() > 0, "The amount due must be positive");
        // OCL BR9: context InsurerPayment::pay(bill)
        //   pre: not self.policy.expiryDate.isBefore(bill.date)
        Constraints.pre("BR9", policy.isValid(bill.getDate()),
                "Policy " + policy.getPolicyNumber() + " expired on " + policy.getExpiryDate());

        boolean covered;
        try {
            covered = verifyCover(bill.getSubtotal());
        } catch (InsurerUnavailableException e) {
            return PaymentResult.failed("Insurer unavailable: " + e.getMessage());
        }
        if (!covered) {
            return PaymentResult.rejected("Insurer " + policy.getInsurer().getName()
                    + " rejected cover for " + bill.getSubtotal());
        }

        BigDecimal surcharge = Money.ZERO;
        for (ServiceType type : ServiceType.values()) {
            surcharge = surcharge.add(applySurcharge(type, bill.getChargeFor(type)));
        }
        surcharge = Money.round(surcharge);

        BigDecimal amountDue = Money.round(bill.getSubtotal().add(surcharge));
        BigDecimal percentageShare = Money.round(
                amountDue.multiply(policy.getCoveragePercentage()).divide(new BigDecimal("100")));
        BigDecimal insurerShare = percentageShare.min(policy.getCoverageLimit());
        BigDecimal clientShare = Money.round(amountDue.subtract(insurerShare));

        if (clientShare.signum() > 0 && !clientShareProvider.authorise(clientShare)) {
            return PaymentResult.rejected("The client's share of " + clientShare + " was declined");
        }

        // OCL BR11: context InsurerPayment::pay(bill)
        //   post: result.insurerShare + result.clientShare = bill.subtotal + result.surcharge
        //         and result.insurerShare <= self.policy.coverageLimit
        Constraints.post("BR11", insurerShare.add(clientShare).compareTo(amountDue) == 0,
                "Insurer and client shares must add up to the amount due");
        Constraints.post("BR11", insurerShare.compareTo(policy.getCoverageLimit()) <= 0,
                "The insurer share must not exceed the coverage limit");
        return PaymentResult.approved(surcharge, insurerShare, clientShare);
    }
}
