package lhm.app;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import lhm.billing.PaymentFailedException;
import lhm.data.SeedData;
import lhm.data.SimulatedInsurer;
import lhm.model.Bill;
import lhm.model.Receipt;
import lhm.model.TreatmentCourse;
import lhm.payment.PaymentProvider;
import lhm.service.LHMSystem;
import lhm.util.ConstraintViolationException;

/**
 * Console demonstration of the "Pay for Treatment" use case. The date is fixed
 * so the output is the same every time the program runs. No GUI is needed
 * (assignment brief).
 */
public final class Main {

    private Main() {
        // entry point only
    }

    public static void main(String[] args) {
        Clock clock = Clock.fixed(Instant.parse("2026-12-08T09:00:00Z"), ZoneOffset.UTC);
        SeedData seed = SeedData.create(clock);
        LHMSystem system = seed.getSystem();
        SimulatedInsurer insurer = seed.getInsurer();

        heading("Treatment courses and the amount due before any insurance surcharge");
        for (TreatmentCourse course : system.listTreatmentCourses()) {
            System.out.printf("%s  %-14s %-9s due %9s  (estimated %s)%n", course.getCourseId(),
                    course.getClient().getName(), course.getStatus(),
                    system.getTreatmentCost(course.getCourseId()), course.getEstimatedCost());
        }

        heading("Scenario 1: client pays TC-001 by card (standard billing)");
        PaymentProvider card = system.chooseClientPayment("VISA", "VISA ending 4417");
        show(system.payForTreatment("TC-001", card));

        heading("Scenario 2: TC-002 insured, insurer system is down (risk R2), then back up");
        PaymentProvider insured = system.chooseInsurerPayment("TC-002", "POL-1001", "MASTERCARD", "MC ending 0099");
        insurer.setAvailable(false);
        attempt(system, "TC-002", insured);
        insurer.setAvailable(true);
        show(system.payForTreatment("TC-002", insured));
        printBill(system, "B-TC-002-2");

        heading("Scenario 3: TC-003 insured with an expired policy (rule BR9)");
        PaymentProvider expired = system.chooseInsurerPayment("TC-003", "POL-2002", "VISA", "VISA ending 5521");
        attempt(system, "TC-003", expired);
        System.out.println("Receptionist falls back to a direct card payment:");
        show(system.payForTreatment("TC-003", system.chooseClientPayment("VISA", "VISA ending 5521")));

        heading("Scenario 4: TC-004 restarted course, card declined, then retried");
        attempt(system, "TC-004", system.chooseClientPayment("VISA", "DECLINED 0000"));
        show(system.payForTreatment("TC-004", system.chooseClientPayment("VISA", "VISA ending 4417")));

        heading("Scenario 5: TC-005 restarted course with an external service");
        show(system.payForTreatment("TC-005", system.chooseClientPayment("VISA", "VISA ending 4417")));

        heading("Scenario 6: paying for TC-001 a second time (rule BR5b)");
        attempt(system, "TC-001", card);

        heading("Scenario 7: a policy that does not belong to the client (rule BR13)");
        try {
            system.chooseInsurerPayment("TC-001", "POL-1001", "VISA", "VISA ending 4417");
        } catch (ConstraintViolationException e) {
            System.out.println("Rejected: " + e.getMessage());
        }

        heading("Audit log");
        system.getAuditLog().forEach(System.out::println);
    }

    private static void attempt(LHMSystem system, String courseId, PaymentProvider provider) {
        try {
            system.payForTreatment(courseId, provider);
            System.out.println("Unexpectedly succeeded");
        } catch (PaymentFailedException e) {
            System.out.println("Receptionist notified: " + e.getMessage());
        } catch (ConstraintViolationException e) {
            System.out.println("Rejected: " + e.getMessage());
        }
    }

    private static void show(Receipt receipt) {
        System.out.println("Receipt issued: " + receipt);
    }

    private static void printBill(LHMSystem system, String billNumber) {
        for (Bill bill : system.getBills()) {
            if (bill.getBillNumber().equals(billNumber) && bill.getReceipt() != null) {
                System.out.println("  services " + bill.getServiceCharges() + ", restart " + bill.getRestartFee()
                        + ", external " + bill.getExternalCharges() + ", surcharge " + bill.getSurcharge()
                        + ", total " + bill.getTotalAmount());
                bill.getPayments().forEach(p -> System.out.println("  " + p));
            }
        }
    }

    private static void heading(String text) {
        System.out.println();
        System.out.println("== " + text + " ==");
    }
}
