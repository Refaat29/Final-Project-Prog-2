package hospital.model;

import java.io.Serializable;
import java.time.LocalDate;

public class Patient implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id;
    private String name, phone, address, emergencyContact;
    private LocalDate dateOfBirth;
    private boolean active = true;

    public Patient(String id, String name, String phone, String address, LocalDate dateOfBirth, String emergencyContact) {
        this.id = id; this.name = name; this.phone = phone; this.address = address;
        this.dateOfBirth = dateOfBirth; this.emergencyContact = emergencyContact;
    }
    public String getId() { return id; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public String getAddress() { return address; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public String getEmergencyContact() { return emergencyContact; }
    public boolean isActive() { return active; }
    public void setName(String name) { this.name = name; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setAddress(String address) { this.address = address; }
    public void setDateOfBirth(LocalDate dateOfBirth) { this.dateOfBirth = dateOfBirth; }
    public void setEmergencyContact(String emergencyContact) { this.emergencyContact = emergencyContact; }
    public void setActive(boolean active) { this.active = active; }
}
