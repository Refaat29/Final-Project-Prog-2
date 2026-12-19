package hospital.service;

import hospital.model.Appointment;
import hospital.model.AppointmentStatus;
import hospital.model.Doctor;
import hospital.model.EventBus;
import hospital.model.HospitalData;
import hospital.model.Patient;
import hospital.model.Result;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Appointment and queue rules. All checks and writes share the HospitalData lock. */
public final class ClinicManager implements ClinicService {
    private final HospitalData data;
    private final EventBus events;
    private QueueOrder queueOrder = new PriorityFirstOrder();

    public ClinicManager(HospitalData data, EventBus events) {
        if (data == null || events == null) throw new IllegalArgumentException("Data and events are required.");
        this.data = data;
        this.events = events;
    }

    @Override public Result<Appointment> book(String patientId, String doctorId, LocalDateTime start) {
        Result<Appointment> result;
        synchronized (data) { result = bookLocked(patientId, doctorId, start); }
        if (result.isOk()) events.publish("APPOINTMENT", "Booked " + result.value().getId());
        return result;
    }

    @Override public Result<Appointment> bookInDepartment(String patientId, String department, LocalDateTime start) {
        Result<Appointment> result;
        synchronized (data) {
            Patient patient = activePatient(patientId);
            if (patient == null) return Result.fail("Choose an active patient.");
            String wanted = clean(department);
            if (wanted == null) return Result.fail("Choose a department.");
            boolean foundDepartment = false;
            result = Result.fail("No active doctor in that department is free at this time.");
            for (Doctor doctor : data.doctors) {
                if (doctor.isActive() && doctor.getDepartment().equalsIgnoreCase(wanted)) {
                    foundDepartment = true;
                    Result<Appointment> attempt = createIfFree(patient, doctor, start);
                    if (attempt.isOk()) { result = attempt; break; }
                }
            }
            if (!foundDepartment) return Result.fail("That department has no active doctors.");
        }
        if (result.isOk()) events.publish("APPOINTMENT", "Booked " + result.value().getId());
        return result;
    }

    private Result<Appointment> bookLocked(String patientId, String doctorId, LocalDateTime start) {
        Patient patient = activePatient(patientId);
        if (patient == null) return Result.fail("Choose an active patient.");
        Doctor doctor = activeDoctor(doctorId);
        if (doctor == null) return Result.fail("Choose an active doctor.");
        return createIfFree(patient, doctor, start);
    }

    private Result<Appointment> createIfFree(Patient patient, Doctor doctor, LocalDateTime start) {
        String problem = slotProblem(doctor, start, null);
        if (problem != null) return Result.fail(problem);
        Appointment made = new Appointment(data.nextId("A"), patient.getId(), doctor.getId(), start);
        data.appointments.add(made);
        return Result.ok(made);
    }

    @Override public Result<Void> reschedule(String appointmentId, LocalDateTime newStart) {
        Result<Void> result;
        synchronized (data) {
            Appointment appointment = data.findAppointment(appointmentId);
            if (appointment == null) return Result.fail("Appointment was not found.");
            if (appointment.getStatus() != AppointmentStatus.BOOKED) return Result.fail("Only booked appointments can be rescheduled.");
            Doctor doctor = activeDoctor(appointment.getDoctorId());
            if (doctor == null) return Result.fail("The appointment's doctor is inactive or missing.");
            String problem = slotProblem(doctor, newStart, appointmentId);
            if (problem != null) return Result.fail(problem);
            appointment.setStart(newStart);
            result = Result.ok(null);
        }
        events.publish("APPOINTMENT", "Rescheduled " + appointmentId);
        return result;
    }

    @Override public Result<Void> cancel(String appointmentId) {
        synchronized (data) {
            Appointment appointment = data.findAppointment(appointmentId);
            if (appointment == null) return Result.fail("Appointment was not found.");
            if (!appointment.getStatus().canMoveTo(AppointmentStatus.CANCELLED)) return Result.fail("This appointment cannot be cancelled in its current status.");
            appointment.setStatus(AppointmentStatus.CANCELLED);
        }
        events.publish("APPOINTMENT", "Cancelled " + appointmentId);
        return Result.ok(null);
    }

    @Override public List<LocalDateTime> freeSlots(String doctorId, LocalDate day) {
        synchronized (data) {
            Doctor doctor = activeDoctor(doctorId);
            if (doctor == null || day == null || doctor.getSlotMinutes() < 1) return List.of();
            List<LocalDateTime> free = new ArrayList<>();
            LocalDateTime start = LocalDateTime.of(day, doctor.getStartTime());
            LocalDateTime closing = LocalDateTime.of(day, doctor.getEndTime());
            while (!start.plusMinutes(doctor.getSlotMinutes()).isAfter(closing)) {
                if (start.isAfter(LocalDateTime.now()) && !hasOverlap(doctor, start, null)) free.add(start);
                start = start.plusMinutes(doctor.getSlotMinutes());
            }
            return free;
        }
    }

    @Override public List<Appointment> schedule(String doctorId, LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from)) return List.of();
        synchronized (data) {
            List<Appointment> found = new ArrayList<>();
            for (Appointment appointment : data.appointments) {
                boolean doctorMatches = doctorId == null || doctorId.equals(appointment.getDoctorId());
                LocalDate date = appointment.getStart().toLocalDate();
                if (doctorMatches && !date.isBefore(from) && !date.isAfter(to)) found.add(appointment);
            }
            found.sort(Comparator.comparing(Appointment::getStart));
            return found;
        }
    }

    @Override public Result<Integer> checkIn(String appointmentId, boolean priority) {
        int token;
        synchronized (data) {
            Appointment appointment = data.findAppointment(appointmentId);
            if (appointment == null) return Result.fail("Appointment was not found.");
            if (appointment.getStatus() != AppointmentStatus.BOOKED) return Result.fail("Only booked appointments can check in.");
            LocalDate today = LocalDate.now();
            token = 1;
            for (Appointment current : data.appointments) {
                if (current.getDoctorId().equals(appointment.getDoctorId()) && current.getCheckInTime() != null
                        && current.getCheckInTime().toLocalDate().equals(today)) token = Math.max(token, current.getToken() + 1);
            }
            appointment.setToken(token);
            appointment.setPriority(priority);
            appointment.setCheckInTime(LocalDateTime.now());
            appointment.setStatus(AppointmentStatus.CHECKED_IN);
        }
        events.publish("QUEUE", "Checked in with token " + token);
        return Result.ok(token);
    }

    @Override public List<Appointment> queue(String doctorId) {
        synchronized (data) {
            List<Appointment> waiting = new ArrayList<>();
            for (Appointment appointment : data.appointments) {
                if (appointment.getStatus() == AppointmentStatus.CHECKED_IN
                        && (doctorId == null || doctorId.equals(appointment.getDoctorId()))) waiting.add(appointment);
            }
            waiting.sort(queueOrder);
            return waiting;
        }
    }

    @Override public Result<Appointment> callNext(String doctorId) {
        Appointment next;
        synchronized (data) {
            List<Appointment> waiting = queue(doctorId);
            if (waiting.isEmpty()) return Result.fail("No patients waiting.");
            next = waiting.get(0);
            if (!next.getStatus().canMoveTo(AppointmentStatus.IN_PROGRESS)) return Result.fail("The next appointment cannot be called.");
            next.setStatus(AppointmentStatus.IN_PROGRESS);
        }
        events.publish("QUEUE", "Called token " + next.getToken());
        return Result.ok(next);
    }

    @Override public Result<Void> markNoShow(String appointmentId) {
        synchronized (data) {
            Appointment appointment = data.findAppointment(appointmentId);
            if (appointment == null) return Result.fail("Appointment was not found.");
            if (!appointment.getStatus().canMoveTo(AppointmentStatus.NO_SHOW)) return Result.fail("This appointment cannot be marked as a no-show.");
            appointment.setStatus(AppointmentStatus.NO_SHOW);
        }
        events.publish("QUEUE", "Marked no-show " + appointmentId);
        return Result.ok(null);
    }

    @Override public Result<Void> setQueueOrder(QueueOrder order) {
        if (order == null) return Result.fail("Choose a queue order.");
        synchronized (data) { queueOrder = order; }
        events.publish("QUEUE", "Queue order changed to " + order.name());
        return Result.ok(null);
    }

    @Override public List<Patient> activePatients() {
        synchronized (data) { return data.patients.stream().filter(Patient::isActive).toList(); }
    }

    @Override public List<Doctor> activeDoctors() {
        synchronized (data) { return data.doctors.stream().filter(Doctor::isActive).toList(); }
    }

    @Override public List<String> departments() {
        synchronized (data) { return List.copyOf(data.departments); }
    }

    private Patient activePatient(String id) {
        Patient patient = id == null ? null : data.findPatient(id);
        return patient != null && patient.isActive() ? patient : null;
    }

    private Doctor activeDoctor(String id) {
        Doctor doctor = id == null ? null : data.findDoctor(id);
        return doctor != null && doctor.isActive() ? doctor : null;
    }

    private String slotProblem(Doctor doctor, LocalDateTime start, String ignoredId) {
        if (start == null || !start.isAfter(LocalDateTime.now())) return "Choose a future appointment time.";
        int slotMinutes = doctor.getSlotMinutes();
        if (slotMinutes < 1) return "The doctor's slot length is invalid.";
        LocalTime time = start.toLocalTime();
        if (time.getSecond() != 0 || start.getNano() != 0) return "Appointment times must use whole minutes.";
        long minutesFromStart = ChronoUnit.MINUTES.between(doctor.getStartTime(), time);
        if (minutesFromStart < 0 || minutesFromStart % slotMinutes != 0) return "Choose a time on the doctor's appointment slot grid.";
        if (time.plusMinutes(slotMinutes).isAfter(doctor.getEndTime())) return "The appointment must end within the doctor's working hours.";
        if (hasOverlap(doctor, start, ignoredId)) return "The doctor already has an appointment during that time.";
        return null;
    }

    private boolean hasOverlap(Doctor doctor, LocalDateTime start, String ignoredId) {
        LocalDateTime end = start.plusMinutes(doctor.getSlotMinutes());
        for (Appointment current : data.appointments) {
            if (current.getId().equals(ignoredId) || !current.getDoctorId().equals(doctor.getId())) continue;
            AppointmentStatus status = current.getStatus();
            if (status != AppointmentStatus.BOOKED && status != AppointmentStatus.CHECKED_IN && status != AppointmentStatus.IN_PROGRESS) continue;
            Doctor existingDoctor = data.findDoctor(current.getDoctorId());
            int existingLength = existingDoctor == null ? doctor.getSlotMinutes() : existingDoctor.getSlotMinutes();
            LocalDateTime existingEnd = current.getStart().plusMinutes(existingLength);
            if (start.isBefore(existingEnd) && current.getStart().isBefore(end)) return true;
        }
        return false;
    }

    private String clean(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
