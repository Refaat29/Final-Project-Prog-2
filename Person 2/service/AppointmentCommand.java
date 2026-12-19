package hospital.service;

import hospital.model.Appointment;
import hospital.model.AppointmentStatus;
import hospital.model.Result;
import java.time.LocalDateTime;

/** A change to an appointment that can also be undone. */
public interface AppointmentCommand<T> {
    Result<T> execute();
    Result<Void> undo();

    /** Creates a booking for one doctor or for the first available doctor in a department. */
    final class Book implements AppointmentCommand<Appointment> {
        private final ClinicManager manager;
        private final String patientId;
        private final String doctorId;
        private final String department;
        private final LocalDateTime start;
        private final boolean byDepartment;
        private Appointment appointment;

        public Book(ClinicManager manager, String patientId, String doctorId, LocalDateTime start) {
            this(manager, patientId, doctorId, null, start, false);
        }

        private Book(ClinicManager manager, String patientId, String doctorId,
                String department, LocalDateTime start, boolean byDepartment) {
            if (manager == null) throw new IllegalArgumentException("Clinic manager is required.");
            this.manager = manager;
            this.patientId = patientId;
            this.doctorId = doctorId;
            this.department = department;
            this.start = start;
            this.byDepartment = byDepartment;
        }

        public static Book inDepartment(ClinicManager manager, String patientId,
                String department, LocalDateTime start) {
            return new Book(manager, patientId, null, department, start, true);
        }

        @Override public Result<Appointment> execute() {
            Result<Appointment> result = manager.bookNow(patientId, doctorId, department, start, byDepartment);
            if (result.isOk()) appointment = result.value();
            return result;
        }

        @Override public Result<Void> undo() {
            if (appointment == null) return Result.fail("This booking command has not succeeded.");
            return manager.undoBooking(appointment, start);
        }
    }

    /** Cancels an appointment and remembers the status that must be restored. */
    final class Cancel implements AppointmentCommand<Void> {
        private final ClinicManager manager;
        private final String appointmentId;
        private Appointment appointment;
        private AppointmentStatus oldStatus;

        public Cancel(ClinicManager manager, String appointmentId) {
            if (manager == null) throw new IllegalArgumentException("Clinic manager is required.");
            this.manager = manager;
            this.appointmentId = appointmentId;
        }

        @Override public Result<Void> execute() {
            Result<AppointmentStatus> result = manager.cancelNow(appointmentId);
            if (!result.isOk()) return Result.fail(result.error());
            oldStatus = result.value();
            appointment = manager.findAppointment(appointmentId);
            return Result.ok(null);
        }

        @Override public Result<Void> undo() {
            if (appointment == null) return Result.fail("This cancellation command has not succeeded.");
            return manager.undoCancellation(appointment, oldStatus);
        }
    }

    /** Reschedules an appointment and remembers its previous start time. */
    final class Reschedule implements AppointmentCommand<Void> {
        private final ClinicManager manager;
        private final String appointmentId;
        private final LocalDateTime newStart;
        private Appointment appointment;
        private LocalDateTime oldStart;

        public Reschedule(ClinicManager manager, String appointmentId, LocalDateTime newStart) {
            if (manager == null) throw new IllegalArgumentException("Clinic manager is required.");
            this.manager = manager;
            this.appointmentId = appointmentId;
            this.newStart = newStart;
        }

        @Override public Result<Void> execute() {
            Result<LocalDateTime> result = manager.rescheduleNow(appointmentId, newStart);
            if (!result.isOk()) return Result.fail(result.error());
            oldStart = result.value();
            appointment = manager.findAppointment(appointmentId);
            return Result.ok(null);
        }

        @Override public Result<Void> undo() {
            if (appointment == null) return Result.fail("This reschedule command has not succeeded.");
            return manager.undoReschedule(appointment, oldStart, newStart);
        }
    }
}
