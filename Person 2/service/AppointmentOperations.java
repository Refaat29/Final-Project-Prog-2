package hospital.service;

import hospital.model.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/** Appointment and clinical workflows owned by Person 2. */
public class AppointmentOperations {
    private final HospitalService service;
    private final AppointmentFactory appointmentFactory = new AppointmentFactory();
    private final AppointmentCommandInvoker commandInvoker = new AppointmentCommandInvoker();

    public AppointmentOperations(HospitalService service) {
        if (service == null) {
            throw new IllegalArgumentException("Hospital service is required.");
        }
        this.service = service;
    }

    public Appointment bookAppointment(String patientId, String doctorId, LocalDateTime start) {
        service.requireAppointmentRole(Role.ADMINISTRATOR, Role.RECEPTIONIST);
        Patient patient = service.activePatientForAppointment(patientId);
        service.activeDoctorForAppointment(doctorId);
        validateSlot(doctorId, start, null);

        final Appointment[] created = new Appointment[1];
        run("Booked appointment for " + patient.getName(), () -> {
            created[0] = appointmentFactory.create(patientId, doctorId, start);
            service.appointmentData().appointments.put(created[0].getId(), created[0]);
        });
        return created[0];
    }

    public void rescheduleAppointment(String id, LocalDateTime start) {
        service.requireAppointmentRole(Role.ADMINISTRATOR, Role.RECEPTIONIST);
        Appointment appointment = service.appointmentById(id);
        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new IllegalArgumentException("Only booked appointments can be rescheduled.");
        }
        validateSlot(appointment.getDoctorId(), start, id);
        run("Rescheduled appointment " + id, () -> appointment.setStart(start));
    }

    public void cancelAppointment(String id) {
        service.requireAppointmentRole(Role.ADMINISTRATOR, Role.RECEPTIONIST);
        Appointment appointment = service.appointmentById(id);
        if (isTerminal(appointment.getStatus())) {
            throw new IllegalArgumentException("A completed or already cancelled appointment cannot be cancelled.");
        }
        run("Cancelled appointment " + id, () -> appointment.setStatus(AppointmentStatus.CANCELLED));
    }

    public void checkIn(String id, boolean priority) {
        service.requireAppointmentRole(Role.ADMINISTRATOR, Role.RECEPTIONIST);
        Appointment appointment = service.appointmentById(id);
        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new IllegalArgumentException("Only booked patients can check in.");
        }
        Patient patient = service.activePatientForAppointment(appointment.getPatientId());
        run("Checked in patient " + patient.getName(), () -> {
            appointment.setStatus(AppointmentStatus.CHECKED_IN);
            appointment.setPriority(priority);
            appointment.setQueueToken(service.nextQueueTokenForAppointment());
        });
    }

    public Appointment callNext() {
        service.requireAppointmentRole(Role.ADMINISTRATOR, Role.DOCTOR);
        List<Appointment> queue = service.getQueue();
        if (queue.isEmpty()) {
            throw new IllegalArgumentException("There are no patients waiting.");
        }
        Appointment next = queue.get(0);
        run("Called queue token " + next.getQueueToken(),
                () -> next.setStatus(AppointmentStatus.IN_PROGRESS));
        return next;
    }

    public void markNoShow(String id) {
        service.requireAppointmentRole(Role.ADMINISTRATOR, Role.RECEPTIONIST);
        Appointment appointment = service.appointmentById(id);
        if (appointment.getStatus() != AppointmentStatus.BOOKED
                && appointment.getStatus() != AppointmentStatus.CHECKED_IN) {
            throw new IllegalArgumentException("This appointment cannot be marked as a no-show.");
        }
        run("Marked appointment as no-show " + id,
                () -> appointment.setStatus(AppointmentStatus.NO_SHOW));
    }

    public Consultation completeConsultation(String appointmentId, String symptoms, String vitals,
            String diagnosis, String notes, String tests, DiscountPolicy policy) {
        service.requireAppointmentRole(Role.ADMINISTRATOR, Role.DOCTOR);
        Appointment appointment = service.appointmentById(appointmentId);
        if (appointment.getStatus() != AppointmentStatus.IN_PROGRESS) {
            throw new IllegalArgumentException("Call the patient from the queue before completing the consultation.");
        }
        String symptomText = required(symptoms, "Symptoms");
        String diagnosisText = required(diagnosis, "Diagnosis");
        Doctor doctor = service.activeDoctorForAppointment(appointment.getDoctorId());
        Patient patient = service.activePatientForAppointment(appointment.getPatientId());

        final Consultation[] created = new Consultation[1];
        run("Completed consultation for " + patient.getName(), () -> {
            String consultationId = service.newAppointmentId("CON");
            created[0] = new Consultation(consultationId, appointment.getId(), patient.getId(),
                    doctor.getId(), symptomText, safeText(vitals), diagnosisText,
                    safeText(notes), safeText(tests));
            service.appointmentData().consultations.put(consultationId, created[0]);
            appointment.setStatus(AppointmentStatus.COMPLETED);

            double subtotal = doctor.getConsultationFee();
            double discount = policy == null ? 0 : policy.discountFor(patient, subtotal);
            String invoiceId = service.newAppointmentId("INV");
            service.appointmentData().invoices.put(invoiceId,
                    new Invoice(invoiceId, patient.getId(), appointment.getId(), subtotal, discount));
        });
        return created[0];
    }

    public Prescription prescribe(String consultationId, String medication, String dosage,
            String frequency, String duration, String instructions, int quantity) {
        service.requireAppointmentRole(Role.ADMINISTRATOR, Role.DOCTOR);
        Consultation consultation = service.consultationById(consultationId);
        String medicine = required(medication, "Medication");
        String dose = required(dosage, "Dosage");
        String schedule = required(frequency, "Frequency");
        String length = required(duration, "Duration");
        if (quantity < 1) {
            throw new IllegalArgumentException("Quantity must be at least one.");
        }

        final Prescription[] created = new Prescription[1];
        run("Added prescription for " + medicine, () -> {
            String prescriptionId = service.newAppointmentId("RX");
            created[0] = new Prescription(prescriptionId, consultation.getPatientId(), consultationId,
                    medicine, dose, schedule, length, safeText(instructions), quantity);
            service.appointmentData().prescriptions.put(prescriptionId, created[0]);
        });
        return created[0];
    }

    private void validateSlot(String doctorId, LocalDateTime start, String ignoredAppointmentId) {
        Doctor doctor = service.activeDoctorForAppointment(doctorId);
        if (start == null || start.isBefore(LocalDateTime.now().plusMinutes(1))) {
            throw new IllegalArgumentException("Choose a future date and time.");
        }
        if (start.getMinute() % 30 != 0 || start.getSecond() != 0 || start.getNano() != 0) {
            throw new IllegalArgumentException(
                    "Appointments start on 30-minute boundaries (for example 09:00 or 09:30).");
        }

        String[] hours = doctor.getWorkingHours().split("-");
        LocalTime begin = LocalTime.parse(hours[0]);
        LocalTime end = LocalTime.parse(hours[1]);
        LocalTime time = start.toLocalTime();
        if (time.isBefore(begin) || time.plusMinutes(30).isAfter(end)) {
            throw new IllegalArgumentException("This time is outside the doctor's working hours ("
                    + doctor.getWorkingHours() + ").");
        }

        for (Appointment current : service.getAppointments()) {
            if (!current.getId().equals(ignoredAppointmentId)
                    && current.getDoctorId().equals(doctorId)
                    && !isTerminal(current.getStatus())
                    && Math.abs(Duration.between(current.getStart(), start).toMinutes()) < 30) {
                throw new IllegalArgumentException("The doctor already has an appointment in that time slot.");
            }
        }
    }

    private boolean isTerminal(AppointmentStatus status) {
        return status == AppointmentStatus.COMPLETED
                || status == AppointmentStatus.CANCELLED
                || status == AppointmentStatus.NO_SHOW;
    }

    private String required(String value, String label) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(label + " is required.");
        }
        return value.trim();
    }

    private String safeText(String value) {
        return value == null ? "" : value.trim();
    }

    private void run(String description, Runnable action) {
        commandInvoker.execute(new AppointmentCommand(service, description, action));
    }
}
