package hospital.app.gui;

import hospital.app.HospitalSystem;
import hospital.billing.*;
import hospital.billing.gui.*;
import hospital.model.User;
import hospital.records.*;
import hospital.records.gui.*;
import hospital.service.*;
import hospital.service.gui.*;
import java.util.List;
import javax.swing.JComponent;

/**
 * Factory: give it a screen name, get the finished screen back.
 *
 * Creating a screen is not just "new Panel()": each one needs the right service, wrapped in the
 * permission Proxy for the logged-in user. That knowledge lives here, in one place, so Main and
 * MainFrame never write "new PatientsPanel(...)" themselves.
 */
public class ScreenFactory {
    /** Screens this factory can build (Dashboard, Reports and Users are built by MainFrame). */
    public static final List<String> SCREENS = List.of(
            "Patients", "Doctors", "Consultation", "Appointments", "Queue", "Inventory", "Dispense", "Billing");

    private final HospitalSystem system;
    private final User user;
    private final RecordsService records;
    private final ConsultationService consultations;
    private final ClinicService clinic;
    private final PharmacyService pharmacy;
    private final BillingService billing;

    public ScreenFactory(HospitalSystem system, User user) {
        this.system = system;
        this.user = user;
        // Every service is wrapped in its Proxy, so the permission check happens whoever calls it.
        records = new RecordsProxy(system.records, user);
        consultations = new ConsultationProxy(system.consultations, user);
        clinic = new ClinicProxy(system.clinic, user);
        pharmacy = new PharmacyProxy(system.pharmacy, user);
        billing = new BillingProxy(system.billing, user);
    }

    public JComponent create(String screen) {
        return switch (screen) {
            case "Patients" -> new PatientsPanel(records);
            case "Doctors" -> new DoctorsPanel(records);
            case "Consultation" -> new ConsultationPanel(consultations, user);
            case "Appointments" -> new AppointmentsPanel(clinic, user.getDoctorId());
            case "Queue" -> new QueuePanel(clinic, system.events);
            case "Inventory" -> new InventoryPanel(pharmacy);
            case "Dispense" -> new DispensePanel(pharmacy);
            case "Billing" -> new BillingPanel(billing, user.getFullName());
            default -> throw new IllegalArgumentException("Unknown screen: " + screen);
        };
    }
}
