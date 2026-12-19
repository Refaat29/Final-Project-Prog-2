package hospital.records;

import hospital.model.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

public class RecordsManager implements RecordsService {

    private static final Pattern PHONE = Pattern.compile("01[0125]\\d{8}");

    private final HospitalData data;
    private final EventBus events;

    public RecordsManager(HospitalData data, EventBus events) {
        this.data = data;
        this.events = events;
    }

    private static String nz(String s) { return s == null ? "" : s.trim(); }

    private static boolean blank(String s) { return s == null || s.trim().isEmpty(); }

    // ---------- patients ----------

    /** Returns an error message, or null when everything is fine. Call inside the lock. */
    private String checkPatient(String name, String phone, LocalDate dob, String ignoreId) {
        if (blank(name)) return "Patient name is required.";
        if (blank(phone)) return "Phone number is required.";
        String ph = phone.trim();
        if (!PHONE.matcher(ph).matches())
            return "Phone must be 11 digits and start with 010, 011, 012 or 015.";
        if (dob == null) return "Date of birth is required.";
        if (dob.isAfter(LocalDate.now())) return "Date of birth cannot be in the future.";
        for (Patient p : data.patients) {
            if (p.getPhone().equals(ph) && !p.getId().equals(ignoreId))
                return "A patient with this phone number already exists (" + p.getId() + ").";
        }
        return null;
    }

    @Override
    public Result<Patient> addPatient(String name, String phone, String address,
                                      LocalDate dob, String emergencyContact) {
        synchronized (data) {
            String err = checkPatient(name, phone, dob, null);
            if (err != null) return Result.fail(err);
            Patient p = new Patient(data.nextId("P"), name.trim(), phone.trim(),
                    nz(address), dob, nz(emergencyContact));
            data.patients.add(p);
            events.publish("PATIENT", "Registered " + p.getId() + " " + p.getName());
            return Result.ok(p);
        }
    }

    @Override
    public Result<Void> updatePatient(String id, String name, String phone, String address,
                                      LocalDate dob, String emergencyContact) {
        synchronized (data) {
            Patient p = data.findPatient(id);
            if (p == null) return Result.fail("Patient not found.");
            String err = checkPatient(name, phone, dob, id);
            if (err != null) return Result.fail(err);
            p.setName(name.trim());
            p.setPhone(phone.trim());
            p.setAddress(nz(address));
            p.setDateOfBirth(dob);
            p.setEmergencyContact(nz(emergencyContact));
            events.publish("PATIENT", "Updated " + p.getId() + " " + p.getName());
            return Result.ok(null);
        }
    }

    @Override
    public Result<Void> setPatientActive(String id, boolean active) {
        synchronized (data) {
            Patient p = data.findPatient(id);
            if (p == null) return Result.fail("Patient not found.");
            p.setActive(active);
            events.publish("PATIENT", (active ? "Activated " : "Deactivated ") + p.getId());
            return Result.ok(null);
        }
    }

    @Override
    public List<Patient> searchPatients(String text, boolean activeOnly) {
        String q = text == null ? "" : text.trim().toLowerCase();
        synchronized (data) {
            List<Patient> out = new ArrayList<>();
            for (Patient p : data.patients) {
                if (activeOnly && !p.isActive()) continue;
                if (q.isEmpty()
                        || p.getId().toLowerCase().contains(q)
                        || p.getName().toLowerCase().contains(q)
                        || p.getPhone().contains(q)) {
                    out.add(p);
                }
            }
            return out;
        }
    }

    @Override
    public Patient patient(String id) {
        synchronized (data) { return data.findPatient(id); }
    }

    @Override
    public List<Appointment> appointmentsOf(String patientId) {
        synchronized (data) {
            List<Appointment> out = new ArrayList<>();
            for (Appointment a : data.appointments)
                if (a.getPatientId().equals(patientId)) out.add(a);
            out.sort(Comparator.comparing(Appointment::getStart).reversed());
            return out;
        }
    }

    @Override
    public List<Invoice> invoicesOf(String patientId) {
        synchronized (data) {
            List<Invoice> out = new ArrayList<>();
            for (Invoice i : data.invoices)
                if (i.getPatientId().equals(patientId)) out.add(i);
            out.sort(Comparator.comparing(Invoice::getCreated).reversed());
            return out;
        }
    }

    @Override
    public List<Consultation> visitsOf(String patientId) {
        synchronized (data) {
            List<Consultation> out = new ArrayList<>();
            for (Consultation c : data.consultations)
                if (c.getPatientId().equals(patientId)) out.add(c);
            out.sort(Comparator.comparing(Consultation::getTime).reversed());
            return out;
        }
    }

    // ---------- doctors and departments ----------

    /** Returns the stored spelling of a department, or null if it does not exist. */
    private String canonicalDepartment(String name) {
        if (blank(name)) return null;
        for (String d : data.departments)
            if (d.equalsIgnoreCase(name.trim())) return d;
        return null;
    }

    private String checkDoctor(String name, String department, String specialty,
                               LocalTime start, LocalTime end, int slotMinutes, double fee) {
        if (blank(name)) return "Doctor name is required.";
        if (blank(specialty)) return "Specialty is required.";
        if (canonicalDepartment(department) == null) return "Department does not exist.";
        if (start == null || end == null) return "Working hours are required.";
        if (!start.isBefore(end)) return "Start time must be before end time.";
        if (slotMinutes < 10 || slotMinutes > 60) return "Slot length must be between 10 and 60 minutes.";
        if (Double.isNaN(fee) || Double.isInfinite(fee) || fee < 0) return "Fee must be 0 or more.";
        return null;
    }

    @Override
    public Result<Doctor> addDoctor(String name, String department, String specialty,
                                    LocalTime start, LocalTime end, int slotMinutes, double fee) {
        synchronized (data) {
            String err = checkDoctor(name, department, specialty, start, end, slotMinutes, fee);
            if (err != null) return Result.fail(err);
            Doctor d = new Doctor(data.nextId("D"), name.trim(), canonicalDepartment(department),
                    specialty.trim(), start, end, slotMinutes, fee);
            data.doctors.add(d);
            // "PATIENT" is used for doctor/department changes so AutoSaver and the screens refresh.
            events.publish("PATIENT", "Added doctor " + d.getId() + " " + d.getName());
            return Result.ok(d);
        }
    }

    @Override
    public Result<Void> updateDoctor(String id, String name, String department, String specialty,
                                     LocalTime start, LocalTime end, int slotMinutes, double fee) {
        synchronized (data) {
            Doctor d = data.findDoctor(id);
            if (d == null) return Result.fail("Doctor not found.");
            String err = checkDoctor(name, department, specialty, start, end, slotMinutes, fee);
            if (err != null) return Result.fail(err);
            d.setName(name.trim());
            d.setDepartment(canonicalDepartment(department));
            d.setSpecialty(specialty.trim());
            d.setStartTime(start);
            d.setEndTime(end);
            d.setSlotMinutes(slotMinutes);
            d.setFee(fee);
            events.publish("PATIENT", "Updated doctor " + d.getId());
            return Result.ok(null);
        }
    }

    @Override
    public Result<Void> setDoctorActive(String id, boolean active) {
        synchronized (data) {
            Doctor d = data.findDoctor(id);
            if (d == null) return Result.fail("Doctor not found.");
            d.setActive(active);
            events.publish("PATIENT", (active ? "Activated doctor " : "Deactivated doctor ") + d.getId());
            return Result.ok(null);
        }
    }

    @Override
    public List<Doctor> doctors(boolean activeOnly) {
        synchronized (data) {
            List<Doctor> out = new ArrayList<>();
            for (Doctor d : data.doctors)
                if (!activeOnly || d.isActive()) out.add(d);
            return out;
        }
    }

    @Override
    public List<Doctor> doctorsIn(String department) {
        synchronized (data) {
            List<Doctor> out = new ArrayList<>();
            for (Doctor d : data.doctors)
                if (d.getDepartment().equalsIgnoreCase(nz(department))) out.add(d);
            return out;
        }
    }

    @Override
    public Result<Void> addDepartment(String name) {
        synchronized (data) {
            if (blank(name)) return Result.fail("Department name is required.");
            if (canonicalDepartment(name) != null) return Result.fail("This department already exists.");
            data.departments.add(name.trim());
            events.publish("PATIENT", "Added department " + name.trim());
            return Result.ok(null);
        }
    }

    @Override
    public List<String> departments() {
        synchronized (data) { return new ArrayList<>(data.departments); }
    }
}