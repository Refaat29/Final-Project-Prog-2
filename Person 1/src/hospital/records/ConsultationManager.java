package hospital.records;

import hospital.model.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class ConsultationManager implements ConsultationService {

    private final HospitalData data;
    private final EventBus events;

    public ConsultationManager(HospitalData data, EventBus events) {
        this.data = data;
        this.events = events;
    }

    private static String nz(String s) { return s == null ? "" : s.trim(); }

    private static boolean blank(String s) { return s == null || s.trim().isEmpty(); }

    @Override
    public List<Consultation> history(String patientId) {
        synchronized (data) {
            List<Consultation> out = new ArrayList<>();
            for (Consultation c : data.consultations)
                if (c.getPatientId().equals(patientId)) out.add(c);
            out.sort(Comparator.comparing(Consultation::getTime).reversed());
            return out;
        }
    }

    @Override
    public List<Prescription> prescriptionsOf(String patientId) {
        synchronized (data) {
            List<Prescription> out = new ArrayList<>();
            for (Prescription p : data.prescriptions)
                if (p.getPatientId().equals(patientId)) out.add(p);
            return out;
        }
    }

    @Override
    public Result<Consultation> complete(String appointmentId, String symptoms, String vitals,
                                         String diagnosis, String notes, String tests) {
        synchronized (data) {
            Appointment a = data.findAppointment(appointmentId);
            if (a == null) return Result.fail("Appointment not found.");
            if (!a.getStatus().canMoveTo(AppointmentStatus.COMPLETED))
                return Result.fail("A visit can only be completed while it is in progress (now: "
                        + a.getStatus() + ").");
            if (blank(symptoms)) return Result.fail("Symptoms are required.");
            if (blank(diagnosis)) return Result.fail("Diagnosis is required.");
            // everything is checked, now change
            Consultation c = new Consultation(data.nextId("C"), a.getId(), a.getPatientId(),
                    a.getDoctorId(), symptoms.trim(), nz(vitals), diagnosis.trim(),
                    nz(notes), nz(tests), LocalDateTime.now());
            data.consultations.add(c);
            a.setStatus(AppointmentStatus.COMPLETED);
            events.publish("CONSULTATION", "Completed visit " + c.getId() + " for appointment " + a.getId());
            return Result.ok(c);
        }
    }

    @Override
    public Result<Prescription> prescribe(String consultationId, String medicationId, String dosage,
                                          String frequency, String duration, String instructions,
                                          int quantity) {
        synchronized (data) {
            Consultation c = data.findConsultation(consultationId);
            if (c == null) return Result.fail("Consultation not found.");
            Medication m = data.findMedication(medicationId);
            if (m == null) return Result.fail("Medication not found.");
            if (blank(dosage)) return Result.fail("Dosage is required.");
            if (blank(frequency)) return Result.fail("Frequency is required.");
            if (quantity < 1 || quantity > 100) return Result.fail("Quantity must be between 1 and 100.");
            Prescription p = new Prescription(data.nextId("R"), c.getId(), c.getPatientId(), m.getId(),
                    dosage.trim(), frequency.trim(), nz(duration), nz(instructions), quantity);
            data.prescriptions.add(p);
            events.publish("CONSULTATION", "Prescribed " + m.getName() + " x" + quantity
                    + " (" + p.getId() + ")");
            return Result.ok(p);
        }
    }

    @Override
    public List<Medication> medications() {
        synchronized (data) { return new ArrayList<>(data.medications); }
    }

    @Override
    public Appointment inProgressOf(String doctorId) {
        synchronized (data) {
            Appointment best = null;
            for (Appointment a : data.appointments) {
                if (a.getDoctorId().equals(doctorId) && a.getStatus() == AppointmentStatus.IN_PROGRESS) {
                    if (best == null || a.getStart().isBefore(best.getStart())) best = a;
                }
            }
            return best;
        }
    }

    @Override
    public Patient patient(String id) {
        synchronized (data) { return data.findPatient(id); }
    }
        @Override
    public Appointment appointment(String id) {
        synchronized (data) { return data.findAppointment(id); }
    }

    @Override
    public Consultation consultation(String id) {
        synchronized (data) { return data.findConsultation(id); }
    }
}