package hospital.service;

import hospital.model.Action;
import hospital.model.Appointment;
import hospital.model.Doctor;
import hospital.model.Patient;
import hospital.model.Permissions;
import hospital.model.Result;
import hospital.model.User;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Permission-checking wrapper. The screen receives this in place of ClinicManager. */
public final class ClinicProxy implements ClinicService {
    private final ClinicService real;
    private final User user;

    public ClinicProxy(ClinicService real, User user) {
        if (real == null) throw new IllegalArgumentException("A clinic service is required.");
        this.real = real;
        this.user = user;
    }

    @Override public Result<Appointment> book(String patientId, String doctorId, LocalDateTime start) {
        if (!allowed(Action.MANAGE_APPOINTMENTS)) return denied("book appointments");
        return real.book(patientId, doctorId, start);
    }

    @Override public Result<Appointment> bookInDepartment(String patientId, String department, LocalDateTime start) {
        if (!allowed(Action.MANAGE_APPOINTMENTS)) return denied("book appointments");
        return real.bookInDepartment(patientId, department, start);
    }

    @Override public Result<Void> reschedule(String appointmentId, LocalDateTime newStart) {
        if (!allowed(Action.MANAGE_APPOINTMENTS)) return denied("reschedule appointments");
        return real.reschedule(appointmentId, newStart);
    }

    @Override public Result<Void> cancel(String appointmentId) {
        if (!allowed(Action.MANAGE_APPOINTMENTS)) return denied("cancel appointments");
        return real.cancel(appointmentId);
    }

    @Override public Result<Void> undo() {
        if (!allowed(Action.MANAGE_APPOINTMENTS)) return denied("undo appointment changes");
        return real.undo();
    }

    @Override public List<LocalDateTime> freeSlots(String doctorId, LocalDate day) {
        return canReadClinic() ? real.freeSlots(doctorId, day) : List.of();
    }

    @Override public List<Appointment> schedule(String doctorId, LocalDate from, LocalDate to) {
        return canReadClinic() ? real.schedule(doctorId, from, to) : List.of();
    }

    @Override public Result<Integer> checkIn(String appointmentId, boolean priority) {
        if (!allowed(Action.MANAGE_APPOINTMENTS)) return denied("check in patients");
        return real.checkIn(appointmentId, priority);
    }

    @Override public List<Appointment> queue(String doctorId) {
        return allowed(Action.CALL_PATIENTS) ? real.queue(doctorId) : List.of();
    }

    @Override public Result<Appointment> callNext(String doctorId) {
        if (!allowed(Action.CALL_PATIENTS)) return denied("call patients");
        return real.callNext(doctorId);
    }

    @Override public Result<Void> markNoShow(String appointmentId) {
        if (!allowed(Action.MANAGE_APPOINTMENTS)) return denied("mark no-shows");
        return real.markNoShow(appointmentId);
    }

    @Override public Result<Void> setQueueOrder(QueueOrder order) {
        if (!allowed(Action.CALL_PATIENTS)) return denied("change the queue order");
        return real.setQueueOrder(order);
    }

    @Override public List<Patient> activePatients() {
        return canReadClinic() ? real.activePatients() : List.of();
    }

    @Override public List<Doctor> activeDoctors() {
        return canReadClinic() ? real.activeDoctors() : List.of();
    }

    @Override public List<String> departments() {
        return canReadClinic() ? real.departments() : List.of();
    }

    private boolean canReadClinic() {
        return allowed(Action.VIEW_RECORDS) || allowed(Action.MANAGE_APPOINTMENTS) || allowed(Action.CALL_PATIENTS);
    }

    private boolean allowed(Action action) { return Permissions.allowed(user, action); }

    private <T> Result<T> denied(String action) {
        return Result.fail("You are not allowed to " + action + ".");
    }
}
