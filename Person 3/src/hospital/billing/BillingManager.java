package hospital.billing;

import hospital.model.Consultation;
import hospital.model.Doctor;
import hospital.model.EventBus;
import hospital.model.HospitalData;
import hospital.model.Invoice;
import hospital.model.InvoiceItem;
import hospital.model.InvoiceStatus;
import hospital.model.Medication;
import hospital.model.Patient;
import hospital.model.Payment;
import hospital.model.Prescription;
import hospital.model.PrescriptionStatus;
import hospital.model.Result;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Invoice and payment rules. Every change runs inside synchronized (data). */
public class BillingManager implements BillingService {
    /** Balances closer to 0 than this count as settled (rounding of doubles). */
    static final double CENT = 0.005;

    private final HospitalData data;
    private final EventBus events;

    public BillingManager(HospitalData data, EventBus events) {
        this.data = data;
        this.events = events;
    }

    @Override
    public List<Consultation> uninvoiced() {
        synchronized (data) {
            List<Consultation> list = new ArrayList<>();
            for (Consultation c : data.consultations)
                if (invoiceFor(c.getId()) == null) list.add(c);
            list.sort(Comparator.comparing(Consultation::getTime, Comparator.nullsLast(Comparator.reverseOrder())));
            return list;
        }
    }

    @Override
    public Result<Invoice> createInvoice(String consultationId, List<InvoiceItem> extraServices,
                                         double discountPercent, String discountReason) {
        synchronized (data) {
            Consultation c = data.findConsultation(consultationId);
            if (c == null) return Result.fail("Consultation not found.");
            if (invoiceFor(consultationId) != null) return Result.fail("This consultation already has an invoice.");
            Doctor doctor = data.findDoctor(c.getDoctorId());
            if (doctor == null) return Result.fail("The consultation's doctor is missing, so the fee is unknown.");

            InvoiceBuilder builder = new InvoiceBuilder(data.nextId("I"), c.getId(), c.getPatientId())
                    .item("Consultation, " + doctor.getName(), 1, doctor.getFee());
            for (Prescription p : data.prescriptions) {
                if (!p.getConsultationId().equals(consultationId) || p.getStatus() == PrescriptionStatus.REJECTED) continue;
                Medication m = data.findMedication(p.getMedicationId());
                if (m == null) return Result.fail("A prescribed medication is missing from the inventory.");
                builder.item(m.getName(), p.getQuantity(), m.getUnitPrice());
            }
            if (extraServices != null)
                for (InvoiceItem extra : extraServices)
                    builder.item(extra.getDescription(), extra.getQuantity(), extra.getUnitPrice());
            builder.discountPercent(discountPercent, discountReason);

            Result<Invoice> built = builder.build();
            if (!built.isOk()) return built;
            data.invoices.add(built.value());
            events.publish("BILLING", "Invoice " + built.value().getId() + " created, total " + money(built.value().total()));
            return built;
        }
    }

    @Override
    public Result<Void> recordPayment(String invoiceId, double amount, String receivedBy) {
        synchronized (data) {
            Invoice inv = data.findInvoice(invoiceId);
            if (inv == null) return Result.fail("Invoice not found.");
            if (inv.getStatus() == InvoiceStatus.PAID) return Result.fail("This invoice is already paid.");
            if (!Double.isFinite(amount) || amount <= 0) return Result.fail("Enter an amount above 0.");
            if (amount > inv.balance() + CENT)
                return Result.fail("That is more than the remaining balance of " + money(inv.balance()) + ".");
            inv.getPayments().add(new Payment(InvoiceBuilder.round(amount), LocalDateTime.now(),
                    receivedBy == null || receivedBy.isBlank() ? "unknown" : receivedBy.trim()));
            inv.setStatus(Math.abs(inv.balance()) < CENT ? InvoiceStatus.PAID : InvoiceStatus.PARTIALLY_PAID);
            events.publish("BILLING", "Payment of " + money(amount) + " on " + inv.getId() + ", balance " + money(inv.balance()));
            return Result.ok(null);
        }
    }

    @Override
    public List<Invoice> invoices(InvoiceStatus filter) {
        synchronized (data) {
            List<Invoice> list = new ArrayList<>();
            for (Invoice i : data.invoices)
                if (filter == null || i.getStatus() == filter) list.add(i);
            list.sort(Comparator.comparing(Invoice::getCreated).reversed());
            return list;
        }
    }

    @Override
    public double unpaidTotal() {
        synchronized (data) {
            double sum = 0;
            for (Invoice i : data.invoices) if (i.getStatus() != InvoiceStatus.PAID) sum += i.balance();
            return InvoiceBuilder.round(sum);
        }
    }

    @Override
    public Patient patient(String id) {
        synchronized (data) { return data.findPatient(id); }
    }

    private Invoice invoiceFor(String consultationId) {
        for (Invoice i : data.invoices) if (i.getConsultationId().equals(consultationId)) return i;
        return null;
    }

    static String money(double v) { return String.format("%.2f EGP", v); }
}
