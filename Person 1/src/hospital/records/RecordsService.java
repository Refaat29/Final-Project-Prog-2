package hospital.records;

import hospital.model.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Reception and admin operations: patients, doctors, departments. */
public interface RecordsService {

    Result<Patient> addPatient(String name, String phone, String address,
                               LocalDate dob, String emergencyContact);

    Result<Void> updatePatient(String id, String name, String phone, String address,
                               LocalDate dob, String emergencyContact);

    Result<Void> setPatientActive(String id, boolean active);

    List<Patient> searchPatients(String text, boolean activeOnly);

    Patient patient(String id);

    List<Appointment> appointmentsOf(String patientId);

    List<Invoice> invoicesOf(String patientId);

    /** Added for the patient file dialog: earlier visits of one patient. */
    List<Consultation> visitsOf(String patientId);

    Result<Doctor> addDoctor(String name, String department, String specialty,
                             LocalTime start, LocalTime end, int slotMinutes, double fee);

    Result<Void> updateDoctor(String id, String name, String department, String specialty,
                              LocalTime start, LocalTime end, int slotMinutes, double fee);

    Result<Void> setDoctorActive(String id, boolean active);

    List<Doctor> doctors(boolean activeOnly);

    List<Doctor> doctorsIn(String department);

    Result<Void> addDepartment(String name);

    List<String> departments();
}