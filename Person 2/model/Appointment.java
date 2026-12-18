package hospital.model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class Appointment implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id, patientId, doctorId;
    private LocalDateTime start;
    private AppointmentStatus status = AppointmentStatus.BOOKED;
    private String queueToken = "-";
    private boolean priority;

    public Appointment(String id, String patientId, String doctorId, LocalDateTime start) {
        this.id = id;
        this.patientId = patientId;
        this.doctorId = doctorId;
        this.start = start;
    }

    public String getId() {
        return id;
    }

    public String getPatientId() {
        return patientId;
    }

    public String getDoctorId() {
        return doctorId;
    }

    public LocalDateTime getStart() {
        return start;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public String getQueueToken() {
        return queueToken;
    }

    public boolean isPriority() {
        return priority;
    }

    public void setStart(LocalDateTime start) {
        this.start = start;
    }

    public void setStatus(AppointmentStatus status) {
        this.status = status;
    }

    public void setQueueToken(String token) {
        queueToken = token;
    }

    public void setPriority(boolean priority) {
        this.priority = priority;
    }
}
