package hospital;

import hospital.app.AuthService;
import hospital.app.ReportService;
import hospital.app.ReportService.DashboardStats;
import hospital.app.storage.*;
import hospital.model.*;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Person 4 checks: accounts, storage, backup, autosave, reports, permissions. */
public class AppTest {
    static int passed = 0;

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("FAILED: " + what);
        passed++;
        System.out.println("ok " + what);
    }

    public static void main(String[] args) throws Exception {
        accounts();
        permissions();
        storage();
        autoSaver();
        reports();
        System.out.println("AppTest: " + passed + " checks passed");
    }

    static void accounts() {
        HospitalData d = new HospitalData();
        EventBus bus = new EventBus();
        AuthService auth = new AuthService(d, bus);
        auth.ensureDefaultUsers();
        auth.ensureDefaultUsers();
        check(d.users.size() == 4, "default users created once, none for DOCTOR");

        check(auth.login("admin", "admin123".toCharArray()).isOk(), "normal login");
        check(auth.login("ADMIN", "admin123".toCharArray()).isOk(), "username is case-insensitive");
        check("Wrong username or password".equals(auth.login("admin", "nope".toCharArray()).error()), "wrong password message");
        check("Wrong username or password".equals(auth.login("ghost", "admin123".toCharArray()).error()), "unknown user gives the same message");
        char[] pw = "admin123".toCharArray();
        auth.login("admin", pw);
        check(pw[0] == '\0', "password array is wiped after login");

        check(AuthService.hash("abc".toCharArray()).equals(AuthService.hash("abc".toCharArray())), "hash is repeatable");
        check(!AuthService.hash("abc".toCharArray()).equals(AuthService.hash("abd".toCharArray())), "different passwords, different hashes");

        check(!auth.addUser("admin", "secret1".toCharArray(), "X", Role.ADMIN, null).isOk(), "duplicate username refused");
        check(!auth.addUser("bob", "12345".toCharArray(), "Bob", Role.ADMIN, null).isOk(), "boundary: 5-character password refused");
        check(auth.addUser("bob", "123456".toCharArray(), "Bob", Role.ADMIN, null).isOk(), "boundary: 6-character password accepted");
        check(!auth.addUser("doc", "secret1".toCharArray(), "Doc", Role.DOCTOR, "D9999").isOk(), "doctor account needs an existing doctor");
        Doctor doc = new Doctor(d.nextId("D"), "Dr Sara", "Cardiology", "Heart", LocalTime.of(9, 0), LocalTime.of(17, 0), 30, 300);
        d.doctors.add(doc);
        check(auth.addUser("doc", "secret1".toCharArray(), "Doc", Role.DOCTOR, doc.getId()).isOk(), "doctor account with a real doctor");

        check(auth.setUserActive("reception", false).isOk(), "deactivate a user");
        check(!auth.login("reception", "reception123".toCharArray()).isOk(), "inactive user cannot log in");
        check(auth.resetPassword("reception", "newpass1".toCharArray()).isOk(), "reset password");
        auth.setUserActive("reception", true);
        check(auth.login("reception", "newpass1".toCharArray()).isOk(), "new password works");
        auth.setUserActive("bob", false);
        check(!auth.setUserActive("admin", false).isOk(), "last active admin cannot be deactivated");
    }

    static void permissions() {
        User reception = new User("r", "h", "R", Role.RECEPTIONIST, null);
        User pharmacist = new User("p", "h", "P", Role.PHARMACIST, null);
        User inactive = new User("a", "h", "A", Role.ADMIN, null);
        inactive.setActive(false);
        check(Permissions.allowed(reception, Action.MANAGE_PATIENTS), "receptionist may manage patients");
        check(!Permissions.allowed(reception, Action.DISPENSE), "receptionist may not dispense");
        check(Permissions.allowed(pharmacist, Action.DISPENSE), "pharmacist may dispense");
        check(!Permissions.allowed(pharmacist, Action.BILL), "pharmacist may not bill");
        check(!Permissions.allowed(null, Action.VIEW_RECORDS), "nobody logged in: refused");
        check(!Permissions.allowed(inactive, Action.MANAGE_USERS), "inactive admin: refused");
    }

    static void storage() throws Exception {
        Path dir = Files.createTempDirectory("hospital-test");
        for (int i = 0; i < 2; i++) { // same checks on both stores (substitutability)
            Path file = dir.resolve("store" + i + ".dat");
            DataStore store = i == 0 ? new FileDataStore(file)
                                     : new BackupDataStore(new FileDataStore(file), file, dir.resolve("store1.bak"));
            String name = store.getClass().getSimpleName();
            check(store.load().patients.isEmpty(), name + ": missing file loads empty data");
            HospitalData d = new HospitalData();
            d.patients.add(new Patient(d.nextId("P"), "Ali", "01012345678", "Alex", LocalDate.of(2000, 1, 1), ""));
            store.save(d);
            HospitalData back = store.load();
            check(back.patients.size() == 1 && back.patients.get(0).getName().equals("Ali"), name + ": save then load");
            check(back.nextId("P").equals("P1002"), name + ": id counter survives");
        }

        // Saving into a folder that doesn't exist fails with StorageException
        FileDataStore broken = new FileDataStore(dir.resolve("missing-folder").resolve("x.dat"));
        try { broken.save(new HospitalData()); check(false, "save into missing folder must fail"); }
        catch (StorageException e) { check(true, "save into missing folder gives StorageException"); }

        // A failed write leaves the old file untouched (a folder blocks the .tmp name)
        Path file = dir.resolve("keep.dat");
        FileDataStore keep = new FileDataStore(file);
        HospitalData d = new HospitalData();
        d.departments.add("Cardiology");
        keep.save(d);
        Path blocker = Path.of(file + ".tmp");
        Files.createDirectory(blocker);
        Files.createFile(blocker.resolve("block"));
        try { keep.save(new HospitalData()); check(false, "blocked save must fail"); }
        catch (StorageException e) { check(true, "blocked save gives StorageException"); }
        check(keep.load().departments.size() == 1, "failed save leaves the old file unchanged");

        // Corrupt main file: the backup is used
        Path main = dir.resolve("main.dat"), bak = dir.resolve("main.bak");
        BackupDataStore store = new BackupDataStore(new FileDataStore(main), main, bak);
        HospitalData first = new HospitalData();
        first.departments.add("First");
        store.save(first);
        HospitalData second = new HospitalData();
        second.departments.add("Second");
        store.save(second);
        check(new FileDataStore(bak).load().departments.contains("First"), "backup holds the previous save");
        Files.writeString(main, "garbage, not a data file");
        BackupDataStore reopened = new BackupDataStore(new FileDataStore(main), main, bak);
        check(reopened.load().departments.contains("First") && reopened.usedBackup(), "corrupt main file: backup loads and is reported");
        reopened.save(second);
        check(new FileDataStore(bak).load().departments.contains("First"), "a damaged file never overwrites the good backup");

        // Both corrupt: a clear failure
        Files.writeString(main, "garbage");
        Files.writeString(bak, "garbage too");
        try { new BackupDataStore(new FileDataStore(main), main, bak).load(); check(false, "both corrupt must fail"); }
        catch (StorageException e) { check(true, "both files corrupt gives StorageException"); }
    }

    static void autoSaver() throws Exception {
        Path dir = Files.createTempDirectory("hospital-autosave");
        Path file = dir.resolve("auto.dat");
        HospitalData d = new HospitalData();
        EventBus bus = new EventBus();
        AutoSaver saver = new AutoSaver(d, new FileDataStore(file), bus);
        bus.subscribe(saver);
        d.departments.add("Neurology");
        bus.publish("PATIENT", "something changed");
        saver.close();
        check(new FileDataStore(file).load().departments.contains("Neurology"), "an event triggers a background save");

        // A failing store: the failure is announced, nothing crashes
        DataStore failing = new DataStore() {
            public HospitalData load() { return new HospitalData(); }
            public void save(HospitalData data) throws StorageException { throw new StorageException("disk full", new IOException()); }
        };
        EventBus bus2 = new EventBus();
        List<String> types = new ArrayList<>();
        bus2.subscribe(e -> types.add(e.type()));
        AutoSaver saver2 = new AutoSaver(d, failing, bus2);
        bus2.subscribe(saver2);
        bus2.publish("PATIENT", "x");
        saver2.close();
        check(types.contains("SAVE_FAILED"), "a failed save publishes SAVE_FAILED");
    }

    static void reports() {
        HospitalData d = new HospitalData();
        EventBus bus = new EventBus();
        ReportService r = new ReportService(d, bus);
        DashboardStats empty = r.stats(LocalDate.now());
        check(empty.patients() == 0 && empty.appointmentsToday() == 0 && empty.revenueToday() == 0, "boundary: empty system shows zeros");

        LocalDate today = LocalDate.now();
        d.patients.add(new Patient(d.nextId("P"), "Ali", "01012345678", "", LocalDate.of(2000, 1, 1), ""));
        d.doctors.add(new Doctor("D1", "Dr Sara", "Cardiology", "Heart", LocalTime.of(9, 0), LocalTime.of(17, 0), 30, 300));
        Appointment booked = new Appointment("A1", "P1001", "D1", today.atTime(10, 0));
        Appointment waiting = new Appointment("A2", "P1001", "D1", today.atTime(10, 30));
        waiting.setStatus(AppointmentStatus.CHECKED_IN);
        Appointment done = new Appointment("A3", "P1001", "D1", today.atTime(11, 0));
        done.setStatus(AppointmentStatus.COMPLETED);
        Appointment cancelled = new Appointment("A4", "P1001", "D1", today.atTime(11, 30));
        cancelled.setStatus(AppointmentStatus.CANCELLED);
        Appointment yesterday = new Appointment("A5", "P1001", "D1", today.minusDays(1).atTime(10, 0));
        d.appointments.addAll(List.of(booked, waiting, done, cancelled, yesterday));

        Invoice invoice = new Invoice("I1", "C1", "P1001", List.of(new InvoiceItem("Visit", 1, 300)), 0, "", LocalDateTime.now());
        invoice.getPayments().add(new Payment(100, LocalDateTime.now(), "accounts"));
        invoice.getPayments().add(new Payment(50, LocalDateTime.now().minusDays(1), "accounts"));
        d.invoices.add(invoice);
        d.medications.add(new Medication("M1", "Ibuprofen", 18, 20, 12));
        d.medications.add(new Medication("M2", "Paracetamol", 120, 30, 8));

        DashboardStats s = r.stats(today);
        check(s.patients() == 1, "stats: patients");
        check(s.appointmentsToday() == 3, "stats: today's appointments exclude cancelled");
        check(s.waiting() == 1, "stats: waiting");
        check(s.completed() == 1, "stats: completed");
        check(s.cancelled() == 1, "stats: cancelled");
        check(s.revenueToday() == 100, "stats: revenue counts only today's payments");
        check(s.lowStock() == 1, "stats: low stock (boundary: quantity below reorder level)");

        check(r.appointmentsPerDay(today.minusDays(1), 3).size() == 3, "chart always has one entry per day");
        check(r.appointmentsPerDay(today.minusDays(1), 3).get(today.minusDays(1)) == 1, "appointments per day counts the right day");
        check(r.revenuePerDay(today.minusDays(1), today).get(today.minusDays(1)) == 50, "revenue per day");
        check(r.appointmentsPerDoctor(today, today).get("Dr Sara") == 3, "appointments per doctor");
        check(r.schedule(today).size() == 4 && r.schedule(today).get(0)[0].equals("10:00"), "schedule is sorted by time");
        bus.publish("PATIENT", "hello");
        check(r.recentActivity(5).size() == 1, "recent activity comes from the event bus");
    }
}
