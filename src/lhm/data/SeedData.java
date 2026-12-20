package lhm.data;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import lhm.model.Client;
import lhm.model.Consultation;
import lhm.model.ExternalHospitalService;
import lhm.model.InsurancePolicy;
import lhm.model.Medicine;
import lhm.model.Operation;
import lhm.model.Practitioner;
import lhm.model.Receptionist;
import lhm.model.ServiceType;
import lhm.model.TreatmentCourse;
import lhm.service.LHMSystem;
import lhm.util.Money;

/**
 * Seed (test) data for the system. All names, addresses and telephone numbers
 * are invented. Phone numbers use the 020 7946 0xxx range that Ofcom reserves
 * for drama. Running {@link #create(Clock)} always yields the same five courses:
 *
 * <pre>
 * TC-001  C001 Daniel Okafor  standard      consultation + medicine           195.00
 * TC-002  C002 Priya Raman    insured       operation + consultation + meds  5320.00
 * TC-003  C003 Marcus Bell    external      consultation + external scan      475.00 (400 + 75)
 * TC-004  C001 Daniel Okafor  restarted     operation (+ 50.00 restart fee)  2050.00
 * TC-005  C001 Daniel Okafor  restart+ext   consultation + scan (+ 50 + 75)    525.00
 * </pre>
 */
public final class SeedData {

    public static final BigDecimal RESTART_FEE = Money.of("50.00");

    private final LHMSystem system;
    private final SimulatedInsurer insurer;
    private final Receptionist receptionist;

    private SeedData(LHMSystem system, SimulatedInsurer insurer, Receptionist receptionist) {
        this.system = system;
        this.insurer = insurer;
        this.receptionist = receptionist;
    }

    public LHMSystem getSystem() {
        return system;
    }

    public SimulatedInsurer getInsurer() {
        return insurer;
    }

    public Receptionist getReceptionist() {
        return receptionist;
    }

    public static SeedData create(Clock clock) {
        LHMSystem system = new LHMSystem(clock, RESTART_FEE);

        Practitioner hart = new Practitioner("S001", "Dr Amelia Hart", "1 Harley Place, London",
                "020 7946 0011", "General Surgery");
        Practitioner menon = new Practitioner("S002", "Dr Rahul Menon", "1 Harley Place, London",
                "020 7946 0012", "Internal Medicine");
        Receptionist grant = new Receptionist("R001", "Olivia Grant", "1 Harley Place, London", "020 7946 0013");
        system.addPractitioner(hart);
        system.addPractitioner(menon);
        system.addReceptionist(grant);

        SimulatedInsurer insurer = new SimulatedInsurer("Northbridge Health", "020 7946 0900");
        insurer.registerPolicy("POL-1001", Money.of("20000.00"));
        insurer.registerPolicy("POL-2002", Money.of("10000.00"));

        Client okafor = system.registerClient("Daniel Okafor", "14 Alder Road, London", "020 7946 0101");
        Client raman = system.registerClient("Priya Raman", "22 Birch Lane, London", "020 7946 0202");
        Client bell = system.registerClient("Marcus Bell", "9 Cedar Court, London", "020 7946 0303");
        okafor.addMedicalHistory("No known allergies");
        raman.addMedicalHistory("Previous knee injury, 2024");

        // Valid policy: insurer pays 80%, surcharges of 10% on operations and 5% on medicine.
        InsurancePolicy valid = new InsurancePolicy("POL-1001", insurer, LocalDate.of(2027, 12, 31),
                Money.of("20000.00"), new BigDecimal("80"));
        valid.setSurchargeRate(ServiceType.OPERATION, new BigDecimal("0.10"));
        valid.setSurchargeRate(ServiceType.MEDICINE, new BigDecimal("0.05"));
        raman.addPolicy(valid);

        // Expired policy, used to exercise rule BR9.
        InsurancePolicy expired = new InsurancePolicy("POL-2002", insurer, LocalDate.of(2026, 6, 30),
                Money.of("10000.00"), new BigDecimal("70"));
        bell.addPolicy(expired);

        // TC-001: standard course, 150.00 + 45.00
        TreatmentCourse tc1 = system.startTreatment(okafor.getClientId(), "S002", 14,
                new Consultation("General consultation", 30, Money.of("5.00")));
        tc1.addService(new Medicine("Amoxicillin course", "Capsule", "500mg", 3, Money.of("15.00")));

        // TC-002: insured course, 5000.00 + 200.00 + 120.00
        TreatmentCourse tc2 = system.startTreatment(raman.getClientId(), "S001", 30,
                new Operation("Knee arthroscopy", Money.of("3000.00"), Money.of("1000.00"),
                        List.of("Dr Amelia Hart", "Dr Ian Shaw")));
        tc2.addService(new Consultation("Pre-operative consultation", 40, Money.of("5.00")));
        tc2.addService(new Medicine("Post-operative painkillers", "Tablet", "50mg", 4, Money.of("30.00")));

        // TC-003: external service, 100.00 + 300.00 + 75.00 provider charge
        TreatmentCourse tc3 = system.startTreatment(bell.getClientId(), "S002", 7,
                new Consultation("Check-up", 20, Money.of("5.00")));
        tc3.addService(new ExternalHospitalService("MRI scan", "St Marlow Hospital",
                Money.of("300.00"), Money.of("75.00")));

        // TC-004: re-started course, 2000.00 + 50.00 restart fee
        TreatmentCourse tc4 = system.startTreatment(okafor.getClientId(), "S001", 21,
                new Operation("Hernia repair", Money.of("1500.00"), Money.of("500.00"),
                        List.of("Dr Amelia Hart")));
        tc4.cancel();
        tc4.restart();

        // TC-005: re-started course with an external service, 100.00 + 300.00 + 75.00 + 50.00
        TreatmentCourse tc5 = system.startTreatment(okafor.getClientId(), "S002", 10,
                new Consultation("Follow-up consultation", 20, Money.of("5.00")));
        tc5.addService(new ExternalHospitalService("Specialist scan", "St Marlow Hospital",
                Money.of("300.00"), Money.of("75.00")));
        tc5.cancel();
        tc5.restart();

        // The contact practitioner estimates each course at the start (case study requirement).
        hart.estimateCost(tc2);
        hart.estimateCost(tc4);
        menon.estimateCost(tc1);
        menon.estimateCost(tc3);
        menon.estimateCost(tc5);

        return new SeedData(system, insurer, grant);
    }
}
