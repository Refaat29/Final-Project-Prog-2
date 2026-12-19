package hospital.billing;

import hospital.model.Medication;
import hospital.model.Patient;
import hospital.model.Prescription;
import hospital.model.Result;
import java.util.List;

/** What the pharmacist can do: stock and dispensing. */
public interface PharmacyService {
    Result<Medication> addMedication(String name, int quantity, int reorderLevel, double unitPrice);
    Result<Void> restock(String medicationId, int amount);
    List<Medication> medications();
    List<Medication> lowStock();
    List<Prescription> pending();
    Result<Void> dispense(String prescriptionId, int amount);
    Result<Void> reject(String prescriptionId, String reason);
    Medication medication(String id);
    Patient patient(String id);
}
