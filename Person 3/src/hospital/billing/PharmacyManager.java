package hospital.billing;

import hospital.model.EventBus;
import hospital.model.HospitalData;
import hospital.model.Medication;
import hospital.model.Patient;
import hospital.model.Prescription;
import hospital.model.PrescriptionStatus;
import hospital.model.Result;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Stock and dispensing rules. Every change runs inside synchronized (data). */
public class PharmacyManager implements PharmacyService {
    private final HospitalData data;
    private final EventBus events;

    public PharmacyManager(HospitalData data, EventBus events) {
        this.data = data;
        this.events = events;
    }

    @Override
    public Result<Medication> addMedication(String name, int quantity, int reorderLevel, double unitPrice) {
        synchronized (data) {
            if (name == null || name.isBlank()) return Result.fail("Medication name is required.");
            String clean = name.trim();
            for (Medication m : data.medications)
                if (m.getName().equalsIgnoreCase(clean)) return Result.fail(clean + " is already in stock. Use Add stock instead.");
            if (quantity < 0) return Result.fail("Quantity can't be negative.");
            if (reorderLevel < 0) return Result.fail("Reorder level can't be negative.");
            if (!Double.isFinite(unitPrice) || unitPrice <= 0) return Result.fail("Unit price must be more than 0.");
            Medication m = new Medication(data.nextId("M"), clean, quantity, reorderLevel, InvoiceBuilder.round(unitPrice));
            data.medications.add(m);
            events.publish("PHARMACY", "Added " + clean + " (" + quantity + " in stock)");
            return Result.ok(m);
        }
    }

    @Override
    public Result<Void> restock(String medicationId, int amount) {
        synchronized (data) {
            Medication m = data.findMedication(medicationId);
            if (m == null) return Result.fail("Medication not found.");
            if (amount < 1) return Result.fail("Add at least 1 unit.");
            if (m.getQuantity() > Integer.MAX_VALUE - amount) return Result.fail("That amount is too large.");
            m.setQuantity(m.getQuantity() + amount);
            events.publish("PHARMACY", "Restocked " + m.getName() + " by " + amount + " (now " + m.getQuantity() + ")");
            return Result.ok(null);
        }
    }

    @Override
    public List<Medication> medications() {
        synchronized (data) {
            List<Medication> list = new ArrayList<>(data.medications);
            list.sort(Comparator.comparing(Medication::getName, String.CASE_INSENSITIVE_ORDER));
            return list;
        }
    }

    @Override
    public List<Medication> lowStock() {
        List<Medication> list = medications();
        list.removeIf(m -> !m.isLowStock());
        return list;
    }

    @Override
    public List<Prescription> pending() {
        synchronized (data) {
            List<Prescription> list = new ArrayList<>();
            for (Prescription p : data.prescriptions)
                if (p.getStatus() == PrescriptionStatus.PENDING || p.getStatus() == PrescriptionStatus.PARTIALLY_DISPENSED)
                    list.add(p);
            return list;
        }
    }

    @Override
    public Result<Void> dispense(String prescriptionId, int amount) {
        synchronized (data) {
            // Check everything first, change nothing until every check passes.
            Prescription p = data.findPrescription(prescriptionId);
            if (p == null) return Result.fail("Prescription not found.");
            if (p.getStatus() == PrescriptionStatus.REJECTED) return Result.fail("This prescription was rejected.");
            if (p.getStatus() == PrescriptionStatus.DISPENSED) return Result.fail("This prescription is already fully dispensed.");
            Medication m = data.findMedication(p.getMedicationId());
            if (m == null) return Result.fail("The prescribed medication is not in the inventory.");
            if (amount < 1) return Result.fail("Dispense at least 1 unit.");
            if (amount > p.remaining()) return Result.fail("Only " + p.remaining() + " left to dispense on this prescription.");
            if (amount > m.getQuantity()) return Result.fail("Only " + m.getQuantity() + " of " + m.getName() + " in stock.");

            m.setQuantity(m.getQuantity() - amount);
            p.setDispensed(p.getDispensed() + amount);
            p.setStatus(p.remaining() == 0 ? PrescriptionStatus.DISPENSED : PrescriptionStatus.PARTIALLY_DISPENSED);
            events.publish("PHARMACY", "Dispensed " + amount + " x " + m.getName() + " for " + p.getId());
            return Result.ok(null);
        }
    }

    @Override
    public Result<Void> reject(String prescriptionId, String reason) {
        synchronized (data) {
            Prescription p = data.findPrescription(prescriptionId);
            if (p == null) return Result.fail("Prescription not found.");
            if (p.getStatus() != PrescriptionStatus.PENDING || p.getDispensed() > 0)
                return Result.fail("Only a prescription with nothing dispensed yet can be rejected.");
            if (reason == null || reason.isBlank()) return Result.fail("Give a reason for rejecting it.");
            p.setStatus(PrescriptionStatus.REJECTED);
            p.setRejectReason(reason.trim());
            events.publish("PHARMACY", "Rejected " + p.getId() + ": " + reason.trim());
            return Result.ok(null);
        }
    }

    @Override
    public Medication medication(String id) {
        synchronized (data) { return data.findMedication(id); }
    }

    @Override
    public Patient patient(String id) {
        synchronized (data) { return data.findPatient(id); }
    }
}
