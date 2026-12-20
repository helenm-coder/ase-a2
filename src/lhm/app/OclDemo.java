package lhm.app;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import lhm.billing.ExternalHospitalBilling;
import lhm.data.SeedData;
import lhm.data.SimulatedInsurer;
import lhm.model.Bill;
import lhm.model.Client;
import lhm.model.Consultation;
import lhm.model.InsurancePolicy;
import lhm.model.Operation;
import lhm.model.Payment;
import lhm.model.PayerType;
import lhm.model.Practitioner;
import lhm.model.Receipt;
import lhm.model.TreatmentCourse;
import lhm.payment.ClientPayment;
import lhm.service.LHMSystem;
import lhm.util.ConstraintViolationException;
import lhm.util.Money;

/**
 * Shows each OCL business rule being enforced. Every line below deliberately
 * breaks one rule and prints the message of the exception that the rule throws.
 * The postconditions cannot be broken from outside, so their results are printed instead.
 * The date is fixed, so the output is the same on every run.
 */
public final class OclDemo {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-08T09:00:00Z"), ZoneOffset.UTC);

    private OclDemo() {
        // entry point only
    }

    public static void main(String[] args) {
        SeedData seed = SeedData.create(CLOCK);
        LHMSystem system = seed.getSystem();
        Client client = new Client("C900", "Test Client", "1 Test Street, London", "020 7946 0900");
        Practitioner doctor = new Practitioner("S900", "Dr Test", "1 Test Street, London", "020 7946 0901", "General");
        Consultation consultation = new Consultation("Consultation", 30, Money.of("5.00"));

        heading("A. Multiplicity constraints");
        expect("BR2  course with no service (1..*)", () -> new TreatmentCourse("TC-1", client, doctor, TODAY, 5, null));
        TreatmentCourse single = new TreatmentCourse("TC-2", client, doctor, TODAY, 5, consultation);
        expect("BR2  removing the last service", () -> single.removeService(consultation));
        expect("BR4  operation with no surgeon (1..*)",
                () -> new Operation("Op", Money.of("10.00"), Money.of("10.00"), List.of()));
        expect("BR8  external billing without an external service",
                () -> new ExternalHospitalBilling(single, null, CLOCK));

        heading("B. Navigation constraints");
        System.out.println("BR13 client.findPolicy(\"POL-1001\") for C002: "
                + system.findClient("C002").findPolicy("POL-1001"));
        expect("BR13 policy POL-1001 used for a course of another client",
                () -> system.chooseInsurerPayment("TC-001", "POL-1001", "VISA", "VISA 4417"));
        expect("BR14 receipt for a payment that does not exist", () -> system.issueReceipt("P-NOPE"));

        heading("C. Pre-conditions");
        expect("BR5a pay for a course that does not exist",
                () -> system.payForTreatment("TC-999", system.chooseClientPayment("VISA", "VISA 4417")));
        ClientPayment card = system.chooseClientPayment("VISA", "VISA 4417");
        system.payForTreatment("TC-001", card);
        expect("BR5b pay for TC-001 a second time", () -> system.payForTreatment("TC-001", card));
        expect("BR9  insurer payment with an expired policy",
                () -> system.payForTreatment("TC-003",
                        system.chooseInsurerPayment("TC-003", "POL-2002", "VISA", "VISA 5521")));
        expect("BR6  cancel a course that is already cancelled", () -> {
            system.cancelTreatment("TC-005");
            system.cancelTreatment("TC-005");
        });
        expect("BR6  restart a course that is active", () -> system.restartTreatment("TC-004"));
        Bill empty = new Bill("B-1", TODAY);
        expect("BR16 pay a bill with nothing due", () -> new ClientPayment("VISA", "VISA 1111").pay(empty));
        expect("BR7  negative charge on a bill",
                () -> empty.addServiceCharge(lhm.model.ServiceType.MEDICINE, Money.of("-0.01")));

        heading("D. Post-conditions (checked inside the code; the values are printed)");
        TreatmentCourse c4 = system.findCourse("TC-004");
        System.out.println("BR6  before cancel(): status " + c4.getStatus());
        system.cancelTreatment("TC-004");
        System.out.println("BR6  after cancel(): status " + c4.getStatus());
        system.restartTreatment("TC-004");
        System.out.println("BR6  after restart(): status " + c4.getStatus() + ", restarted = " + c4.isRestarted());
        SimulatedInsurer insurer = seed.getInsurer();
        Receipt receipt = system.payForTreatment("TC-002",
                system.chooseInsurerPayment("TC-002", "POL-1001", "MASTERCARD", "MC 0099"));
        TreatmentCourse c2 = system.findCourse("TC-002");
        System.out.println("BR15 course status " + c2.getStatus() + ", final cost " + c2.getFinalCost()
                + ", receipt amount " + receipt.getAmount());
        for (Bill bill : system.getBills()) {
            if (bill.getReceipt() != null && bill.getBillNumber().startsWith("B-TC-002")) {
                for (Payment p : bill.getPayments()) {
                    System.out.println("BR11 " + p.getPayer() + " pays " + p.getAmount());
                }
                System.out.println("BR11 shares add up to the total " + bill.getTotalAmount()
                        + " (insurer limit " + system.findClient("C002").findPolicy("POL-1001").getCoverageLimit() + ")");
            }
        }
        System.out.println("BR12 bill status " + system.getBills().get(system.getBills().size() - 1).getStatus()
                + " with one receipt " + receipt.getReceiptNo());

        heading("E. Invariants");
        expect("BR1  person with a blank name",
                () -> new Client("C901", " ", "1 Test Street, London", "020 7946 0900"));
        expect("BR3  planned duration of zero days",
                () -> new TreatmentCourse("TC-3", client, doctor, TODAY, 0, consultation));
        expect("BR4  consultation of zero minutes", () -> new Consultation("Consultation", 0, Money.of("5.00")));
        expect("BR10 coverage percentage of 100.01", () -> new InsurancePolicy("POL-1", insurer,
                TODAY.plusYears(1), Money.of("1000.00"), new BigDecimal("100.01")));
        expect("BR14 payment of 0.00", () -> new Payment("P-1", Money.of("0.00"), TODAY, PayerType.CLIENT));
        expect("BR12 receipt of 0.00", () -> new Receipt("R-1", TODAY, Money.of("0.00")));
        expect("BR16 client payment with a blank method", () -> new ClientPayment(" ", "VISA 1111"));
    }

    private static void expect(String what, Runnable action) {
        try {
            action.run();
            System.out.println(what + " -> NOT REJECTED (unexpected)");
        } catch (ConstraintViolationException e) {
            System.out.println(what + "\n       -> " + e.getMessage());
        }
    }

    private static void heading(String text) {
        System.out.println();
        System.out.println("== " + text + " ==");
    }
}
