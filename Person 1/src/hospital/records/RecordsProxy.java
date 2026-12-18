package hospital.records;

import hospital.model.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Same interface as the real service; checks Permissions first, then delegates. */
public class RecordsProxy implements RecordsService {

    private final RecordsService real;
    private final User user;

    public RecordsProxy(RecordsService real, User user) {
        this.real = real;
        this.user = user;
    }

    private boolean can(Action a) { return Permissions.allowed(user, a); }

    private static <T> Result<T> denied(String what) {
        return Result.fail("You are not allowed to " + what + ".");
    }

    @Override
    public Result<Patient> addPatient(String name, String phone, String address,
                                      LocalDate dob, String emergencyContact) {
        if (!can(Action.MANAGE_PATIENTS)) return denied("register patients");
        return real.addPatient(name, phone, address, dob, emergencyContact);
    }

    @Override
    public Result<Void> updatePatient(String id, String name, String phone, String address,
                                      LocalDate dob, String emergencyContact) {
        if (!can(Action.MANAGE_PATIENTS)) return denied("edit patients");
        return real.updatePatient(id, name, phone, address, dob, emergencyContact);
    }

    @Override
    public Result<Void> setPatientActive(String id, boolean active) {
        if (!can(Action.MANAGE_PATIENTS)) return denied("change a patient's status");
        return real.setPatientActive(id, active);
    }

    @Override
    public List<Patient> searchPatients(String text, boolean activeOnly) {
        if (!can(Action.VIEW_RECORDS)) return List.of();
        return real.searchPatients(text, activeOnly);
    }

    @Override
    public Patient patient(String id) {
        if (!can(Action.VIEW_RECORDS)) return null;
        return real.patient(id);
    }

    @Override
    public List<Appointment> appointmentsOf(String patientId) {
        if (!can(Action.VIEW_RECORDS)) return List.of();
        return real.appointmentsOf(patientId);
    }

    @Override
    public List<Invoice> invoicesOf(String patientId) {
        if (!can(Action.VIEW_RECORDS)) return List.of();
        return real.invoicesOf(patientId);
    }

    @Override
    public List<Consultation> visitsOf(String patientId) {
        if (!can(Action.VIEW_RECORDS)) return List.of();
        return real.visitsOf(patientId);
    }

    @Override
    public Result<Doctor> addDoctor(String name, String department, String specialty,
                                    LocalTime start, LocalTime end, int slotMinutes, double fee) {
        if (!can(Action.MANAGE_DOCTORS)) return denied("add doctors");
        return real.addDoctor(name, department, specialty, start, end, slotMinutes, fee);
    }

    @Override
    public Result<Void> updateDoctor(String id, String name, String department, String specialty,
                                     LocalTime start, LocalTime end, int slotMinutes, double fee) {
        if (!can(Action.MANAGE_DOCTORS)) return denied("edit doctors");
        return real.updateDoctor(id, name, department, specialty, start, end, slotMinutes, fee);
    }

    @Override
    public Result<Void> setDoctorActive(String id, boolean active) {
        if (!can(Action.MANAGE_DOCTORS)) return denied("change a doctor's status");
        return real.setDoctorActive(id, active);
    }

    @Override
    public List<Doctor> doctors(boolean activeOnly) {
        if (!can(Action.VIEW_RECORDS)) return List.of();
        return real.doctors(activeOnly);
    }

    @Override
    public List<Doctor> doctorsIn(String department) {
        if (!can(Action.VIEW_RECORDS)) return List.of();
        return real.doctorsIn(department);
    }

    @Override
    public Result<Void> addDepartment(String name) {
        if (!can(Action.MANAGE_DOCTORS)) return denied("add departments");
        return real.addDepartment(name);
    }

    @Override
    public List<String> departments() {
        if (!can(Action.VIEW_RECORDS)) return List.of();
        return real.departments();
    }
}