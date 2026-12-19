package hospital.billing;

import hospital.model.Action;
import hospital.model.Medication;
import hospital.model.Patient;
import hospital.model.Permissions;
import hospital.model.Prescription;
import hospital.model.Result;
import hospital.model.User;
import java.util.List;

/** Proxy: same interface as the real service; checks Permissions first, then delegates. */
public class PharmacyProxy implements PharmacyService {
    private final PharmacyService real;
    private final User user;

    public PharmacyProxy(PharmacyService real, User user) {
        this.real = real;
        this.user = user;
    }

    private boolean can(Action a) { return Permissions.allowed(user, a); }
    private boolean canView() { return can(Action.MANAGE_STOCK) || can(Action.DISPENSE); }

    private static <T> Result<T> denied(String what) {
        return Result.fail("You are not allowed to " + what + ".");
    }

    @Override
    public Result<Medication> addMedication(String name, int quantity, int reorderLevel, double unitPrice) {
        if (!can(Action.MANAGE_STOCK)) return denied("add medications");
        return real.addMedication(name, quantity, reorderLevel, unitPrice);
    }

    @Override
    public Result<Void> restock(String medicationId, int amount) {
        if (!can(Action.MANAGE_STOCK)) return denied("add stock");
        return real.restock(medicationId, amount);
    }

    @Override
    public List<Medication> medications() { return canView() ? real.medications() : List.of(); }

    @Override
    public List<Medication> lowStock() { return canView() ? real.lowStock() : List.of(); }

    @Override
    public List<Prescription> pending() { return canView() ? real.pending() : List.of(); }

    @Override
    public Result<Void> dispense(String prescriptionId, int amount) {
        if (!can(Action.DISPENSE)) return denied("dispense medication");
        return real.dispense(prescriptionId, amount);
    }

    @Override
    public Result<Void> reject(String prescriptionId, String reason) {
        if (!can(Action.DISPENSE)) return denied("reject prescriptions");
        return real.reject(prescriptionId, reason);
    }

    @Override
    public Medication medication(String id) { return canView() ? real.medication(id) : null; }

    @Override
    public Patient patient(String id) { return canView() ? real.patient(id) : null; }
}
