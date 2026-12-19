package hospital.service;

/**
 * A named request that runs one appointment change through safe persistence.
 */
public final class AppointmentCommand {
    private final HospitalService service;
    private final String description;
    private final Runnable action;

    public AppointmentCommand(HospitalService service, String description, Runnable action) {
        if (service == null || description == null || action == null) {
            throw new IllegalArgumentException("Command values cannot be null.");
        }
        this.service = service;
        this.description = description;
        this.action = action;
    }

    public void execute() {
        service.commitAppointmentChange(description, action);
    }
}
