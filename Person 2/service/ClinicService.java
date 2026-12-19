package hospital.service;

import hospital.model.Appointment;
import hospital.model.Doctor;
import hospital.model.Patient;
import hospital.model.Result;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Public API used by appointment and queue screens. */
public interface ClinicService {
    Result<Appointment> book(String patientId, String doctorId, LocalDateTime start);
    Result<Appointment> bookInDepartment(String patientId, String department, LocalDateTime start);
    Result<Void> reschedule(String appointmentId, LocalDateTime newStart);
    Result<Void> cancel(String appointmentId);
    Result<Void> undo();
    List<LocalDateTime> freeSlots(String doctorId, LocalDate day);
    List<Appointment> schedule(String doctorId, LocalDate from, LocalDate to);
    Result<Integer> checkIn(String appointmentId, boolean priority);
    List<Appointment> queue(String doctorId);
    Result<Appointment> callNext(String doctorId);
    Result<Void> markNoShow(String appointmentId);
    /** Returns a result so an unauthorized strategy change can be reported safely. */
    Result<Void> setQueueOrder(QueueOrder order);
    List<Patient> activePatients();
    List<Doctor> activeDoctors();
    List<String> departments();
}
