package hospital.model;

import java.io.Serializable;

public class User implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String username, fullName, doctorId;
    private final Role role;
    private String passwordHash;
    private boolean active = true;

    public User(String username, String passwordHash, String fullName, Role role, String doctorId) {
        this.username = username; this.passwordHash = passwordHash; this.fullName = fullName;
        this.role = role; this.doctorId = doctorId;
    }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getFullName() { return fullName; }
    public Role getRole() { return role; }
    public String getDoctorId() { return doctorId; }
    public boolean isActive() { return active; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public void setActive(boolean active) { this.active = active; }
}
