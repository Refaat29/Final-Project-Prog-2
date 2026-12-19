package hospital;

import hospital.billing.*;
import hospital.model.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Person 3 tests: pharmacy and billing. Needs only the shared core. Run: java hospital.BillingTest */
public class BillingTest {
    static int passed = 0;

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("FAILED: " + what);
        passed++;
        System.out.println("ok " + what);
    }

    static boolean near(double a, double b) { return Math.abs(a - b) < 0.005; }

    public static void main(String[] args) throws Exception {
        pharmacyStock();
        dispensing();
        builder();
        invoicesAndPayments();
        permissions();
        concurrentDispensing();
        System.out.println("BillingTest: all " + passed + " checks passed");
    }

    // ---------- helpers that build data straight from the core ----------

    static HospitalData data() {
        HospitalData d = new HospitalData();
        d.patients.add(new Patient("P1", "Ali Hassan", "01012345678", "Alexandria", LocalDate.of(1990, 5, 1), ""));
        d.doctors.add(new Doctor("D1", "Dr Sara", "Cardiology", "Heart", LocalTime.of(9, 0), LocalTime.of(17, 0), 30, 300));
        d.appointments.add(new Appointment("A1", "P1", "D1", LocalDateTime.of(2030, 1, 5, 10, 0)));
        d.consultations.add(new Consultation("C1", "A1", "P1", "D1", "Chest pain", "BP 120/80",
                "Angina", "", "ECG", LocalDateTime.of(2030, 1, 5, 10, 20)));
        return d;
    }

    static Prescription prescribe(HospitalData d, String id, String medId, int qty) {
        Prescription p = new Prescription(id, "C1", "P1", medId, "1 tablet", "Twice a day", "5 days", "After food", qty);
        d.prescriptions.add(p);
        return p;
    }

    static User user(Role role) { return new User(role.name().toLowerCase(), "x", role.name(), role, null); }

    // ---------- stock ----------

    static void pharmacyStock() {
        HospitalData d = data();
        EventBus bus = new EventBus();
        AtomicInteger events = new AtomicInteger();
        bus.subscribe(e -> events.incrementAndGet());
        PharmacyService s = new PharmacyManager(d, bus);

        Result<Medication> para = s.addMedication("Paracetamol 500 mg", 20, 5, 15);
        check(para.isOk(), "add medication");
        check(para.value().getId().startsWith("M"), "medication gets an M id");
        check(events.get() == 1, "adding publishes one event");
        check(!s.addMedication("paracetamol 500 MG", 5, 1, 15).isOk(), "duplicate name refused, any case");
        check(!s.addMedication("  ", 5, 1, 15).isOk(), "blank name refused");
        check(!s.addMedication("Ibuprofen", -1, 1, 10).isOk(), "negative quantity refused");
        check(!s.addMedication("Ibuprofen", 1, -1, 10).isOk(), "negative reorder level refused");
        check(!s.addMedication("Ibuprofen", 1, 1, 0).isOk(), "price 0 refused");
        check(!s.addMedication("Ibuprofen", 1, 1, Double.NaN).isOk(), "price NaN refused");
        check(s.addMedication("Zinc", 0, 0, 3).isOk(), "boundary: quantity 0 allowed");

        String id = para.value().getId();
        check(!s.restock(id, 0).isOk(), "restock 0 refused");
        check(!s.restock("M0", 5).isOk(), "restock unknown medication refused");
        check(s.restock(id, 5).isOk() && para.value().getQuantity() == 25, "restock adds to stock");

        Medication low = s.addMedication("Insulin", 4, 4, 120).value();
        check(low.isLowStock(), "boundary: quantity equal to reorder level is low stock");
        check(s.lowStock().size() == 2, "low stock list has Insulin and Zinc");
        check(s.medications().get(0).getName().equals("Insulin"), "medications sorted by name");
    }

    // ---------- dispensing ----------

    static void dispensing() {
        HospitalData d = data();
        PharmacyService s = new PharmacyManager(d, new EventBus());
        Medication m = s.addMedication("Amoxicillin", 6, 2, 25).value();
        Prescription p = prescribe(d, "R1", m.getId(), 10);

        check(s.pending().size() == 1, "new prescription is pending");
        check(!s.dispense("R1", 0).isOk(), "dispense 0 refused");
        check(!s.dispense("R1", 11).isOk(), "more than prescribed refused");
        Result<Void> tooMuch = s.dispense("R1", 7);
        check(!tooMuch.isOk(), "more than stock refused");
        check(m.getQuantity() == 6 && p.getDispensed() == 0, "failed dispense changes nothing");
        check(s.dispense("R1", 6).isOk(), "boundary: exactly the stock passes");
        check(m.getQuantity() == 0 && p.getDispensed() == 6, "stock and prescription updated together");
        check(p.getStatus() == PrescriptionStatus.PARTIALLY_DISPENSED, "partial fill marks PARTIALLY_DISPENSED");
        check(!s.dispense("R1", 1).isOk(), "out of stock refused");
        s.restock(m.getId(), 10);
        check(s.dispense("R1", 4).isOk(), "rest dispensed after restock");
        check(p.getStatus() == PrescriptionStatus.DISPENSED && p.remaining() == 0, "full fill marks DISPENSED");
        check(!s.dispense("R1", 1).isOk(), "dispensing a finished prescription refused");
        check(s.pending().isEmpty(), "finished prescription leaves the pending list");
        check(!s.reject("R1", "late").isOk(), "can't reject after dispensing");

        Prescription q = prescribe(d, "R2", m.getId(), 3);
        check(!s.reject("R2", " ").isOk(), "reject needs a reason");
        check(s.reject("R2", "Allergy to penicillin").isOk(), "reject a pending prescription");
        check(q.getStatus() == PrescriptionStatus.REJECTED, "rejected status set");
        check(!s.dispense("R2", 1).isOk(), "rejected prescription can't be dispensed");

        prescribe(d, "R3", "M404", 1);
        check(!s.dispense("R3", 1).isOk(), "medication missing from inventory refused");
        check(!s.dispense("R404", 1).isOk(), "unknown prescription refused");
    }

    // ---------- builder ----------

    static void builder() {
        check(!new InvoiceBuilder("I1", "C1", "P1").build().isOk(), "builder: no items refused");
        check(!new InvoiceBuilder("I1", "C1", "P1").item("X", 0, 10).build().isOk(), "builder: quantity 0 refused");
        check(!new InvoiceBuilder("I1", "C1", "P1").item("X", 1, -1).build().isOk(), "builder: negative price refused");
        check(!new InvoiceBuilder("I1", "C1", "P1").item("", 1, 1).build().isOk(), "builder: blank description refused");
        check(!new InvoiceBuilder("I1", "C1", "P1").item("X", 1, 10).discountPercent(101, "x").build().isOk(),
                "builder: discount above 100 refused");
        check(!new InvoiceBuilder("I1", "C1", "P1").item("X", 1, 10).discountPercent(-1, "x").build().isOk(),
                "builder: negative discount refused");
        check(!new InvoiceBuilder("I1", "C1", "P1").item("X", 1, 10).discountPercent(10, "").build().isOk(),
                "builder: discount without a reason refused");
        check(new InvoiceBuilder("I1", "C1", "P1").item("X", 1, 10).discountPercent(100, "Charity").build().isOk(),
                "builder boundary: 100% discount allowed");

        Invoice inv = new InvoiceBuilder("I1", "C1", "P1")
                .item("Consultation", 1, 300).item("Paracetamol", 2, 15).discountPercent(10, "Staff family")
                .build().value();
        check(near(inv.subtotal(), 330) && near(inv.getDiscount(), 33) && near(inv.total(), 297), "builder totals");
        check(inv.getStatus() == InvoiceStatus.UNPAID, "new invoice is UNPAID");
    }

    // ---------- invoices and payments ----------

    static void invoicesAndPayments() {
        HospitalData d = data();
        EventBus bus = new EventBus();
        PharmacyService pharmacy = new PharmacyManager(d, bus);
        BillingService s = new BillingManager(d, bus);
        Medication para = pharmacy.addMedication("Paracetamol", 50, 5, 15).value();
        Medication vit = pharmacy.addMedication("Vitamin D", 50, 5, 40).value();
        prescribe(d, "R1", para.getId(), 2);
        prescribe(d, "R2", vit.getId(), 1);
        pharmacy.reject("R2", "Patient has it at home");

        check(s.uninvoiced().size() == 1, "consultation waits for an invoice");
        check(!s.createInvoice("C404", null, 0, "").isOk(), "unknown consultation refused");
        check(!s.createInvoice("C1", null, 150, "x").isOk(), "bad discount refused through the service");
        check(d.invoices.isEmpty(), "refused invoice is not saved");

        List<InvoiceItem> extras = new ArrayList<>();
        extras.add(new InvoiceItem("ECG", 1, 150));
        Result<Invoice> r = s.createInvoice("C1", extras, 0, "");
        check(r.isOk(), "create invoice");
        Invoice inv = r.value();
        check(inv.getItems().size() == 3, "fee + one medication (rejected left out) + one service");
        check(near(inv.total(), 300 + 30 + 150), "total is fee + medication + service");
        check(s.uninvoiced().isEmpty(), "invoiced consultation leaves the list");
        check(!s.createInvoice("C1", null, 0, "").isOk(), "second invoice for one consultation refused");

        check(!s.recordPayment(inv.getId(), 0, "acc").isOk(), "payment 0 refused");
        check(!s.recordPayment(inv.getId(), -10, "acc").isOk(), "negative payment refused");
        check(!s.recordPayment(inv.getId(), Double.NaN, "acc").isOk(), "NaN payment refused");
        check(!s.recordPayment(inv.getId(), Double.POSITIVE_INFINITY, "acc").isOk(), "infinite payment refused");
        check(!s.recordPayment(inv.getId(), 480.01, "acc").isOk(), "boundary: balance + 0.01 refused");
        check(!s.recordPayment("I404", 10, "acc").isOk(), "unknown invoice refused");

        check(s.recordPayment(inv.getId(), 200, "acc").isOk(), "partial payment");
        check(inv.getStatus() == InvoiceStatus.PARTIALLY_PAID && near(inv.balance(), 280), "PARTIALLY_PAID with balance 280");
        check(near(s.unpaidTotal(), 280), "unpaid total follows the balance");
        check(s.invoices(InvoiceStatus.PARTIALLY_PAID).size() == 1 && s.invoices(InvoiceStatus.PAID).isEmpty(), "status filter");
        check(s.recordPayment(inv.getId(), 280, "acc").isOk(), "boundary: paying exactly the balance");
        check(inv.getStatus() == InvoiceStatus.PAID && near(inv.balance(), 0), "fully paid marks PAID");
        check(!s.recordPayment(inv.getId(), 1, "acc").isOk(), "payment on a paid invoice refused");
        check(inv.getPayments().size() == 2, "payment history kept");
        check(near(s.unpaidTotal(), 0), "nothing unpaid left");

        d.consultations.add(new Consultation("C2", "A1", "P1", "D404", "", "", "", "", "", LocalDateTime.now()));
        check(!s.createInvoice("C2", null, 0, "").isOk(), "consultation with a missing doctor refused");
    }

    // ---------- proxies (unauthorized operations) ----------

    static void permissions() {
        HospitalData d = data();
        EventBus bus = new EventBus();
        PharmacyService realPharmacy = new PharmacyManager(d, bus);
        BillingService realBilling = new BillingManager(d, bus);
        Medication m = realPharmacy.addMedication("Paracetamol", 10, 2, 15).value();
        prescribe(d, "R1", m.getId(), 2);

        PharmacyService asAccountant = new PharmacyProxy(realPharmacy, user(Role.ACCOUNTANT));
        PharmacyService asPharmacist = new PharmacyProxy(realPharmacy, user(Role.PHARMACIST));
        PharmacyService asAdmin = new PharmacyProxy(realPharmacy, user(Role.ADMIN));
        BillingService billAsPharmacist = new BillingProxy(realBilling, user(Role.PHARMACIST));
        BillingService billAsAccountant = new BillingProxy(realBilling, user(Role.ACCOUNTANT));

        Result<Void> denied = asAccountant.dispense("R1", 1);
        check(!denied.isOk() && denied.error().startsWith("You are not allowed"), "accountant can't dispense");
        check(m.getQuantity() == 10, "refused call changed nothing");
        check(asAccountant.medications().isEmpty(), "accountant sees no stock");
        check(asPharmacist.dispense("R1", 1).isOk(), "pharmacist can dispense");
        check(!asAdmin.dispense("R1", 1).isOk(), "admin can't dispense");
        check(asAdmin.restock(m.getId(), 5).isOk(), "admin can restock");
        check(!billAsPharmacist.createInvoice("C1", null, 0, "").isOk(), "pharmacist can't bill");
        check(billAsPharmacist.invoices(null).isEmpty(), "pharmacist sees no invoices");
        check(billAsAccountant.createInvoice("C1", null, 0, "").isOk(), "accountant can bill");

        User inactive = user(Role.PHARMACIST);
        inactive.setActive(false);
        check(!new PharmacyProxy(realPharmacy, inactive).dispense("R1", 1).isOk(), "inactive user refused");
        check(!new PharmacyProxy(realPharmacy, null).restock(m.getId(), 1).isOk(), "no user refused");
    }

    // ---------- simultaneous users ----------

    static void concurrentDispensing() throws InterruptedException {
        HospitalData d = data();
        PharmacyService s = new PharmacyManager(d, new EventBus());
        Medication m = s.addMedication("Paracetamol", 5, 1, 15).value();
        Prescription p = prescribe(d, "R1", m.getId(), 10);

        AtomicInteger ok = new AtomicInteger();
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < 10; i++)
            threads.add(new Thread(() -> { if (s.dispense("R1", 1).isOk()) ok.incrementAndGet(); }));
        for (Thread t : threads) t.start();
        for (Thread t : threads) t.join();
        check(ok.get() == 5, "10 pharmacists at once: exactly 5 succeed");
        check(m.getQuantity() == 0 && p.getDispensed() == 5, "stock never goes below 0");
    }
}
