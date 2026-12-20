package lhm.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import lhm.billing.BillingFactory;
import lhm.billing.PaymentFailedException;
import lhm.billing.TreatmentBilling;
import lhm.model.Bill;
import lhm.model.Client;
import lhm.model.InsurancePolicy;
import lhm.model.InsurerUnavailableException;
import lhm.model.Payment;
import lhm.model.Practitioner;
import lhm.model.Receipt;
import lhm.model.Receptionist;
import lhm.model.Service;
import lhm.model.TreatmentCourse;
import lhm.model.CourseStatus;
import lhm.payment.ClientPayment;
import lhm.payment.InsurerPayment;
import lhm.payment.PaymentProvider;
import lhm.util.Constraints;
import lhm.util.Money;

/**
 * The system class (facade) from the A1 class diagram. The receptionist's
 * requests arrive here; it finds the objects involved, builds the right
 * billing object and records the outcome. Storage is in memory only.
 */
public class LHMSystem {

    private final Clock clock;
    private final BigDecimal restartFee;
    private final Map<String, Client> clients = new LinkedHashMap<>();
    private final Map<String, Practitioner> practitioners = new LinkedHashMap<>();
    private final Map<String, Receptionist> receptionists = new LinkedHashMap<>();
    private final Map<String, TreatmentCourse> courses = new LinkedHashMap<>();
    private final List<Bill> bills = new ArrayList<>();
    private final List<String> auditLog = new ArrayList<>();

    private int clientCounter;
    private int courseCounter;

    public LHMSystem(Clock clock, BigDecimal restartFee) {
        this.clock = Objects.requireNonNull(clock, "The system needs a clock");
        Constraints.inv("BR6", restartFee != null && restartFee.signum() > 0, "The restart fee must be positive");
        this.restartFee = Money.round(restartFee);
    }

    // ---- registration and treatment management ------------------------------------------

    public Client registerClient(String name, String address, String phone) {
        clientCounter++;
        Client client = new Client(String.format("C%03d", clientCounter), name, address, phone);
        clients.put(client.getClientId(), client);
        return client;
    }

    public void addPractitioner(Practitioner practitioner) {
        practitioners.put(practitioner.getStaffId(), practitioner);
    }

    public void addReceptionist(Receptionist receptionist) {
        receptionists.put(receptionist.getStaffId(), receptionist);
    }

    public Client findClient(String clientId) {
        Client client = clients.get(clientId);
        Constraints.pre("BR3", client != null, "No client with id " + clientId);
        return client;
    }

    public Practitioner findPractitioner(String staffId) {
        Practitioner practitioner = practitioners.get(staffId);
        Constraints.pre("BR3", practitioner != null, "No practitioner with id " + staffId);
        return practitioner;
    }

    public TreatmentCourse startTreatment(String clientId, String practitionerId,
                                          int plannedDurationDays, Service firstService) {
        courseCounter++;
        TreatmentCourse course = new TreatmentCourse(String.format("TC-%03d", courseCounter),
                findClient(clientId), findPractitioner(practitionerId),
                LocalDate.now(clock), plannedDurationDays, firstService);
        courses.put(course.getCourseId(), course);
        return course;
    }

    /**
     * OCL BR5a: context LHMSystem::findCourse(courseId: String): TreatmentCourse
     *   pre: self.courses->exists(c | c.courseId = courseId)
     */
    public TreatmentCourse findCourse(String courseId) {
        TreatmentCourse course = courses.get(courseId);
        Constraints.pre("BR5a", course != null, "No treatment course with id " + courseId);
        return course;
    }

    public void cancelTreatment(String courseId) {
        findCourse(courseId).cancel();
    }

    public void restartTreatment(String courseId) {
        findCourse(courseId).restart();
    }

    /** A full list of treatment courses, in id order (case study: requested by the site manager). */
    public List<TreatmentCourse> listTreatmentCourses() {
        List<TreatmentCourse> list = new ArrayList<>(courses.values());
        list.sort(Comparator.comparing(TreatmentCourse::getCourseId));
        return Collections.unmodifiableList(list);
    }

    // ---- the Pay for Treatment use case ----------------------------------------------------

    /** The amount due for a course before any insurance surcharge. */
    public BigDecimal getTreatmentCost(String courseId) {
        TreatmentCourse course = findCourse(courseId);
        return BillingFactory.forCourse(course, null, clock, restartFee).calculateTotal();
    }

    /** True if the policy exists, has not expired, and is known to its insurer. */
    public boolean verifyInsuranceCover(String policyNumber) {
        InsurancePolicy policy = findPolicy(policyNumber);
        if (policy == null || !policy.isValid(LocalDate.now(clock))) {
            return false;
        }
        try {
            return policy.getInsurer().confirmCover(policyNumber, Money.ZERO);
        } catch (InsurerUnavailableException e) {
            return false;
        }
    }

    /** The receptionist chooses direct payment by the client. */
    public ClientPayment chooseClientPayment(String method, String cardDetails) {
        return new ClientPayment(method, cardDetails);
    }

    /**
     * The receptionist chooses to claim on one of the client's insurance policies;
     * the client's own share is taken with the given method.
     *
     * <pre>
     * context LHMSystem::chooseInsurerPayment(courseId, policyNumber, method, cardDetails)
     *   pre BR13: self.findCourse(courseId).client.policies->exists(p | p.policyNumber = policyNumber)
     * </pre>
     */
    public InsurerPayment chooseInsurerPayment(String courseId, String policyNumber,
                                               String method, String cardDetails) {
        TreatmentCourse course = findCourse(courseId);
        InsurancePolicy policy = course.getClient().findPolicy(policyNumber);
        Constraints.pre("BR13", policy != null,
                "Policy " + policyNumber + " does not belong to " + course.getClient().getName());
        return new InsurerPayment(policy, new ClientPayment(method, cardDetails));
    }

    /**
     * Pays for a treatment course using the chosen provider and returns the receipt.
     * The attempt is logged whether it succeeds or not.
     *
     * <pre>
     * context LHMSystem::payForTreatment(courseId: String, provider: PaymentProvider): Receipt
     *   pre BR5a: self.courses->exists(c | c.courseId = courseId)
     *   pre BR5b: self.courses->any(c | c.courseId = courseId).status = CourseStatus::ACTIVE
     *   post BR15: result.amount = course.finalCost and course.status = CourseStatus::PAID
     * </pre>
     *
     * @throws PaymentFailedException if the payment is not approved
     */
    public Receipt payForTreatment(String courseId, PaymentProvider provider) {
        TreatmentCourse course = findCourse(courseId);
        Constraints.pre("BR5b", course.getStatus() == CourseStatus.ACTIVE,
                "Course " + courseId + " is " + course.getStatus() + " and cannot be paid for");
        TreatmentBilling billing = BillingFactory.forCourse(course, provider, clock, restartFee);
        billing.setAttemptNumber(billsForCourse(courseId) + 1);
        try {
            Receipt receipt = billing.processPayment();
            bills.add(billing.getLastBill());
            auditLog.add("PAID " + courseId + " " + receipt.getAmount() + " receipt " + receipt.getReceiptNo());
            return receipt;
        } catch (PaymentFailedException e) {
            bills.add(billing.getLastBill());
            auditLog.add("NOT PAID " + courseId + " " + e.getMessage());
            throw e;
        }
    }

    /** Finds the receipt for a payment id so it can be issued again. */
    public Receipt issueReceipt(String paymentId) {
        for (Bill bill : bills) {
            for (Payment payment : bill.getPayments()) {
                if (payment.getPaymentId().equals(paymentId)) {
                    return bill.getReceipt();
                }
            }
        }
        Constraints.pre("BR14", false, "No payment with id " + paymentId);
        return null;
    }

    public List<Bill> getBills() {
        return Collections.unmodifiableList(bills);
    }

    public List<String> getAuditLog() {
        return Collections.unmodifiableList(auditLog);
    }

    /** How many bills (successful or failed) already exist for a course. */
    private int billsForCourse(String courseId) {
        int count = 0;
        for (Bill bill : bills) {
            if (bill.getBillNumber().startsWith("B-" + courseId + "-")) {
                count++;
            }
        }
        return count;
    }

    private InsurancePolicy findPolicy(String policyNumber) {
        for (Client client : clients.values()) {
            InsurancePolicy policy = client.findPolicy(policyNumber);
            if (policy != null) {
                return policy;
            }
        }
        return null;
    }
}
