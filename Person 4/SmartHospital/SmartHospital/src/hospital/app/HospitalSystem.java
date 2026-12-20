package hospital.app;

import hospital.app.storage.AutoSaver;
import hospital.app.storage.BackupDataStore;
import hospital.app.storage.FileDataStore;
import hospital.app.storage.StorageException;
import hospital.billing.BillingManager;
import hospital.billing.PharmacyManager;
import hospital.model.EventBus;
import hospital.model.HospitalData;
import hospital.records.ConsultationManager;
import hospital.records.RecordsManager;
import hospital.service.ClinicManager;
import java.nio.file.Path;
import java.util.List;
import javax.swing.JOptionPane;

/**
 * Singleton + Facade.
 *
 * Singleton: the whole app must share ONE in-memory database and ONE event bus. If two copies
 * existed, one screen could book an appointment the other screen never sees. So the constructor
 * is private and the only way in is getInstance().
 *
 * Facade: the rest of the app (Main, ScreenFactory) talks to this one object instead of knowing
 * how storage, autosave, seeding and the five managers are created and connected.
 */
public final class HospitalSystem {
    private static HospitalSystem instance;

    public final EventBus events = new EventBus();
    public final HospitalData data;
    public final AuthService auth;
    public final ReportService reports;
    public final RecordsManager records;            // Person 1
    public final ConsultationManager consultations; // Person 1
    public final ClinicManager clinic;              // Person 2
    public final PharmacyManager pharmacy;          // Person 3
    public final BillingManager billing;            // Person 3

    /** The one shared instance, created the first time someone asks for it. */
    public static synchronized HospitalSystem getInstance() {
        if (instance == null) instance = new HospitalSystem();
        return instance;
    }

    private HospitalSystem() {
        Path file = Path.of("hospital.dat");
        BackupDataStore store = new BackupDataStore(new FileDataStore(file), file, Path.of("hospital.bak"));
        data = load(store);

        AutoSaver saver = new AutoSaver(data, store, events);
        events.subscribe(saver);
        Runtime.getRuntime().addShutdownHook(new Thread(saver::close));

        seedDepartments();
        auth = new AuthService(data, events);
        auth.ensureDefaultUsers();
        reports = new ReportService(data, events);

        // One real service per module, all on the same data and the same event bus.
        records = new RecordsManager(data, events);
        consultations = new ConsultationManager(data, events);
        clinic = new ClinicManager(data, events);
        pharmacy = new PharmacyManager(data, events);
        billing = new BillingManager(data, events);
    }

    private static HospitalData load(BackupDataStore store) {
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
}
