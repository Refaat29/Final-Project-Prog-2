package hospital.records;

import hospital.model.*;
import java.util.List;

public class ConsultationProxy implements ConsultationService {

    private final ConsultationService real;
    private final User user;

    public ConsultationProxy(ConsultationService real, User user) {
        this.real = real;
        this.user = user;
    }

    private boolean can(Action a) { return Permissions.allowed(user, a); }

    private static <T> Result<T> denied(String what) {
        return Result.fail("You are not allowed to " + what + ".");
    }

    @Override
    public List<Consultation> history(String patientId) {
        if (!can(Action.VIEW_RECORDS)) return List.of();
        return real.history(patientId);
    }

    @Override
    public List<Prescription> prescriptionsOf(String patientId) {
        if (!can(Action.VIEW_RECORDS)) return List.of();
        return real.prescriptionsOf(patientId);
    }

    @Override
    public Result<Consultation> complete(String appointmentId, String symptoms, String vitals,
                                         String diagnosis, String notes, String tests) {
        if (!can(Action.CONSULT)) return denied("complete a consultation");
        return real.complete(appointmentId, symptoms, vitals, diagnosis, notes, tests);
    }

    @Override
    public Result<Prescription> prescribe(String consultationId, String medicationId, String dosage,
                                          String frequency, String duration, String instructions,
                                          int quantity) {
        if (!can(Action.CONSULT)) return denied("write prescriptions");
        return real.prescribe(consultationId, medicationId, dosage, frequency, duration,
                instructions, quantity);
    }

    @Override
    public List<Medication> medications() {
        if (!can(Action.CONSULT)) return List.of();
        return real.medications();
    }

    @Override
    public Appointment inProgressOf(String doctorId) {
        if (!can(Action.CONSULT)) return null;
        return real.inProgressOf(doctorId);
    }

    @Override
    public Patient patient(String id) {
        if (!can(Action.VIEW_RECORDS)) return null;
        return real.patient(id);
    }
}