package hospital.model;

import java.io.Serializable;

public class Prescription implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id, consultationId, patientId, medicationId, dosage, frequency, duration, instructions;
    private final int quantity;
    private int dispensed;
    private PrescriptionStatus status = PrescriptionStatus.PENDING;
    private String rejectReason;

    public Prescription(String id, String consultationId, String patientId, String medicationId, String dosage,
                        String frequency, String duration, String instructions, int quantity) {
        this.id = id; this.consultationId = consultationId; this.patientId = patientId;
        this.medicationId = medicationId; this.dosage = dosage; this.frequency = frequency;
        this.duration = duration; this.instructions = instructions; this.quantity = quantity;
    }
    public String getId() { return id; }
    public String getConsultationId() { return consultationId; }
    public String getPatientId() { return patientId; }
    public String getMedicationId() { return medicationId; }
    public String getDosage() { return dosage; }
    public String getFrequency() { return frequency; }
    public String getDuration() { return duration; }
    public String getInstructions() { return instructions; }
    public int getQuantity() { return quantity; }
    public int getDispensed() { return dispensed; }
    public PrescriptionStatus getStatus() { return status; }
    public String getRejectReason() { return rejectReason; }
    public int remaining() { return quantity - dispensed; }
    public void setDispensed(int dispensed) { this.dispensed = dispensed; }
    public void setStatus(PrescriptionStatus status) { this.status = status; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
}
