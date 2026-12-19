package hospital;

import hospital.app.AuthService;
import hospital.app.ReportService;
import hospital.app.gui.LoginFrame;
import hospital.app.gui.MainFrame;
import hospital.app.gui.Services;
import hospital.app.storage.*;
import hospital.model.*;
import hospital.ui.Theme;
import java.nio.file.Path;
import java.util.List;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/** Builds everything once, then shows the login screen. */
public class Main {
    private final EventBus events = new EventBus();
    private HospitalData data;
    private AuthService auth;
    private ReportService reports;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Main().start());
    }

    private void start() {
        Theme.install();
        Path file = Path.of("hospital.dat");
        BackupDataStore store = new BackupDataStore(new FileDataStore(file), file, Path.of("hospital.bak"));
        data = loadData(store);

        AutoSaver saver = new AutoSaver(data, store, events);
        events.subscribe(saver);
        Runtime.getRuntime().addShutdownHook(new Thread(saver::close));

        seedDepartments();
        auth = new AuthService(data, events);
        auth.ensureDefaultUsers();
        reports = new ReportService(data, events);

        // WIRING (one line per module once it exists):
        // RecordsManager records = new RecordsManager(data, events);
        // ClinicManager clinic = new ClinicManager(data, events);
        // PharmacyManager pharmacy = new PharmacyManager(data, events);   BillingManager billing = ...
        showLogin();
    }

    private HospitalData loadData(BackupDataStore store) {
        try {
            HospitalData loaded = store.load();
            if (store.usedBackup())
                JOptionPane.showMessageDialog(null, "The main data file was damaged. The last backup was loaded.",
                        "Backup restored", JOptionPane.WARNING_MESSAGE);
            return loaded;
        } catch (StorageException e) {
            JOptionPane.showMessageDialog(null, e.getMessage() + "\nThe app starts with empty data.",
                    "Could not load data", JOptionPane.ERROR_MESSAGE);
            return new HospitalData();
        }
    }

    private void seedDepartments() {
        synchronized (data) {
            if (data.departments.isEmpty())
                data.departments.addAll(List.of("Cardiology", "Pediatrics", "Dermatology", "Neurology",
                        "Orthopedics", "General Medicine", "Dentistry"));
        }
    }

    private void showLogin() {
        new LoginFrame(auth, this::openMainWindow).setVisible(true);
    }

    private void openMainWindow(User user) {
        Services services = new Services(auth, reports);
        services.onLogout = this::showLogin;
        // WIRING: each screen gets its service wrapped in the proxy for this user, for example
        // services.screens.put("Patients", () -> new PatientsPanel(new RecordsProxy(records, user)));
        // services.screens.put("Appointments", () -> new AppointmentsPanel(new ClinicProxy(clinic, user), doctorIdOrNull));
        new MainFrame(user, services, events).setVisible(true);
    }
}
