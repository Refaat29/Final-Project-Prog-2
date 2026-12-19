package hospital.model;

import java.io.Serializable;
import java.time.LocalTime;

public class Doctor implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id;
    private String name, department, specialty;
    private LocalTime startTime, endTime;
    private int slotMinutes;
    private double fee;
    private boolean active = true;

    public Doctor(String id, String name, String department, String specialty,
                  LocalTime startTime, LocalTime endTime, int slotMinutes, double fee) {
        this.id = id; this.name = name; this.department = department; this.specialty = specialty;
        this.startTime = startTime; this.endTime = endTime; this.slotMinutes = slotMinutes; this.fee = fee;
    }
    public String getId() { return id; }
    public String getName() { return name; }
    public String getDepartment() { return department; }
    public String getSpecialty() { return specialty; }
    public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; }
    public int getSlotMinutes() { return slotMinutes; }
    public double getFee() { return fee; }
    public boolean isActive() { return active; }
    public void setName(String name) { this.name = name; }
    public void setDepartment(String department) { this.department = department; }
    public void setSpecialty(String specialty) { this.specialty = specialty; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    public void setSlotMinutes(int slotMinutes) { this.slotMinutes = slotMinutes; }
    public void setFee(double fee) { this.fee = fee; }
    public void setActive(boolean active) { this.active = active; }
}
