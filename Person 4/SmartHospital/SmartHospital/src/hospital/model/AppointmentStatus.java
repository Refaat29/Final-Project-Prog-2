package hospital.model;

public enum AppointmentStatus {
    BOOKED, CHECKED_IN, IN_PROGRESS, COMPLETED, CANCELLED, NO_SHOW;

    /** The one place the allowed moves are written. Persons 1 and 2 both use it. */
    public boolean canMoveTo(AppointmentStatus next) {
        switch (this) {
            case BOOKED:      return next == CHECKED_IN || next == CANCELLED || next == NO_SHOW;
            case CHECKED_IN:  return next == IN_PROGRESS || next == CANCELLED || next == NO_SHOW;
            case IN_PROGRESS: return next == COMPLETED || next == NO_SHOW; // NO_SHOW = did not answer when called
            default:          return false; // COMPLETED, CANCELLED, NO_SHOW are final
        }
    }
}
