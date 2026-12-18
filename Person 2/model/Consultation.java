package hospital.model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class Consultation implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id, appointmentId, patientId, doctorId, symptoms, vitalSigns, diagnosis, notes, tests;
    private final LocalDateTime createdAt;

    public Consultation(String id, String appointmentId, String patientId, String doctorId, String symptoms,
            String vitals, String diagnosis, String notes, String tests) {
        this.id = id;
        this.appointmentId = appointmentId;
        this.patientId = patientId;
        this.doctorId = doctorId;
        this.symptoms = symptoms;
        vitalSigns = vitals;
        this.diagnosis = diagnosis;
        this.notes = notes;
        this.tests = tests;
        createdAt = LocalDateTime.now();
    }

    public String getId() {
        return id;
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public String getPatientId() {
        return patientId;
    }

    public String getDoctorId() {
        return doctorId;
    }

    public String getSymptoms() {
        return symptoms;
    }

    public String getVitalSigns() {
        return vitalSigns;
    }

    public String getDiagnosis() {
        return diagnosis;
    }

    public String getNotes() {
        return notes;
    }

    public String getTests() {
        return tests;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
