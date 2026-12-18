package hospital.service;

/** Runs appointment commands through one simple entry point. */
public final class AppointmentCommandInvoker {
    public void execute(AppointmentCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("An appointment command is required.");
        }
        command.execute();
    }
}
