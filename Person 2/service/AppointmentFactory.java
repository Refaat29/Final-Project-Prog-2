package hospital.service;

import hospital.model.Appointment;
import java.time.LocalDateTime;
import java.util.UUID;

/** Keeps appointment creation and ID generation in one small place. */
public class AppointmentFactory {
    public Appointment create(String patientId, String doctorId, LocalDateTime start) {
        return new Appointment("APT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(), patientId, doctorId,
                start);
    }
}
