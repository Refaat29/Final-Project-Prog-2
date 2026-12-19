package hospital.app;

import hospital.model.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;

public class AuthService {
    private static final int MIN_PASSWORD = 6;

    private final HospitalData data;
    private final EventBus events;

    public AuthService(HospitalData data, EventBus events) { this.data = data; this.events = events; }

    public Result<User> login(String username, char[] password) {
        try {
            User u = find(username);
            if (u == null || !u.isActive() || !u.getPasswordHash().equals(hash(password)))
                return Result.fail("Wrong username or password");
            return Result.ok(u);
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    public Result<User> addUser(String username, char[] password, String fullName, Role role, String doctorId) {
        try {
            synchronized (data) {
                if (username == null || username.isBlank()) return Result.fail("Username is required.");
                if (find(username) != null) return Result.fail("That username is already taken.");
                if (password.length < MIN_PASSWORD) return Result.fail("Password must be at least " + MIN_PASSWORD + " characters.");
                if (fullName == null || fullName.isBlank()) return Result.fail("Full name is required.");
                if (role == null) return Result.fail("Choose a role.");
                if (role == Role.DOCTOR && data.findDoctor(doctorId) == null) return Result.fail("A doctor account needs an existing doctor.");
                User u = new User(username.trim(), hash(password), fullName.trim(), role, role == Role.DOCTOR ? doctorId : null);
                data.users.add(u);
                events.publish("USER", "User added: " + u.getUsername());
                return Result.ok(u);
            }
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    public Result<Void> setUserActive(String username, boolean active) {
        synchronized (data) {
            User u = find(username);
            if (u == null) return Result.fail("User not found.");
            if (!active && u.getRole() == Role.ADMIN && activeAdmins() == 1 && u.isActive())
                return Result.fail("The last active administrator can't be deactivated.");
            u.setActive(active);
            events.publish("USER", "User " + username + (active ? " activated" : " deactivated"));
            return Result.ok(null);
        }
    }

    public Result<Void> resetPassword(String username, char[] newPassword) {
        try {
            synchronized (data) {
                User u = find(username);
                if (u == null) return Result.fail("User not found.");
                if (newPassword.length < MIN_PASSWORD) return Result.fail("Password must be at least " + MIN_PASSWORD + " characters.");
                u.setPasswordHash(hash(newPassword));
                events.publish("USER", "Password reset for " + username);
                return Result.ok(null);
            }
        } finally {
            Arrays.fill(newPassword, '\0');
        }
    }

    public List<User> users() {
        synchronized (data) { return new ArrayList<>(data.users); }
    }

    /** First run only: one account per role except DOCTOR (the admin adds doctor accounts). */
    public void ensureDefaultUsers() {
        synchronized (data) {
            if (!data.users.isEmpty()) return;
            addDefault("admin", "admin123", "Admin User", Role.ADMIN);
            addDefault("reception", "reception123", "Reception Desk", Role.RECEPTIONIST);
            addDefault("pharmacy", "pharmacy123", "Pharmacy Desk", Role.PHARMACIST);
            addDefault("accounts", "accounts123", "Accounts Desk", Role.ACCOUNTANT);
            events.publish("USER", "Default accounts created");
        }
    }

    public static String hash(char[] password) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(new String(password).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available", e);
        }
    }

    private void addDefault(String username, String password, String fullName, Role role) {
        data.users.add(new User(username, hash(password.toCharArray()), fullName, role, null));
    }

    private User find(String username) {
        if (username == null) return null;
        for (User u : data.users) if (u.getUsername().equalsIgnoreCase(username.trim())) return u;
        return null;
    }

    private int activeAdmins() {
        int n = 0;
        for (User u : data.users) if (u.getRole() == Role.ADMIN && u.isActive()) n++;
        return n;
    }
}
