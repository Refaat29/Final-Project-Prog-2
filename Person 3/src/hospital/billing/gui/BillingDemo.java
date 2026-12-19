package hospital.billing.gui;

import hospital.billing.BillingManager;
import hospital.billing.BillingService;
import hospital.billing.PharmacyManager;
import hospital.billing.PharmacyService;
import hospital.model.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

/** Opens Person 3's screens alone with sample data, before MainFrame exists. */
public class BillingDemo {
    public static void main(String[] args) {
        HospitalData d = new HospitalData();
        EventBus bus = new EventBus();
        PharmacyService pharmacy = new PharmacyManager(d, bus);
        BillingService billing = new BillingManager(d, bus);

        d.patients.add(new Patient("P1001", "Ali Hassan", "01012345678", "Alexandria", LocalDate.of(1990, 5, 1), ""));
        d.doctors.add(new Doctor("D1002", "Dr Sara Adel", "Cardiology", "Heart", LocalTime.of(9, 0), LocalTime.of(17, 0), 30, 300));
        d.appointments.add(new Appointment("A1003", "P1001", "D1002", LocalDateTime.now().minusHours(2)));
        d.consultations.add(new Consultation("C1004", "A1003", "P1001", "D1002", "Chest pain", "BP 120/80",
                "Stable angina", "", "ECG", LocalDateTime.now().minusHours(1)));
        Medication para = pharmacy.addMedication("Paracetamol 500 mg", 40, 10, 15).value();
        Medication aspirin = pharmacy.addMedication("Aspirin 81 mg", 6, 10, 8).value();
        pharmacy.addMedication("Amoxicillin 500 mg", 0, 5, 25);
        d.prescriptions.add(new Prescription("R1005", "C1004", "P1001", para.getId(), "1 tablet", "Twice a day", "5 days", "After food", 10));
        d.prescriptions.add(new Prescription("R1006", "C1004", "P1001", aspirin.getId(), "1 tablet", "Once a day", "30 days", "", 30));

        SwingUtilities.invokeLater(() -> {
            JTabbedPane tabs = new JTabbedPane();
            InventoryPanel inventory = new InventoryPanel(pharmacy);
            DispensePanel dispense = new DispensePanel(pharmacy);
            BillingPanel bills = new BillingPanel(billing, "Demo accountant");
            tabs.addTab("Inventory", inventory);
            tabs.addTab("Dispense", dispense);
            tabs.addTab("Billing", bills);
            tabs.addChangeListener(e -> { inventory.refresh(); dispense.refresh(); bills.refresh(); });
            JFrame f = new JFrame("Person 3: pharmacy and billing");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.add(tabs);
            f.setSize(1200, 760);
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }
}
