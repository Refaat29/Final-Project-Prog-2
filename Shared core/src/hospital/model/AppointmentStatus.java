package hospital.model;

public enum AppointmentStatus {
    BOOKED, CHECKED_IN, IN_PROGRESS, COMPLETED, CANCELLED, NO_SHOW;

    /** The one place the allowed moves are written. */
    public boolean canMoveTo(AppointmentStatus next) {
        switch (this) {
            case BOOKED:      return next == CHECKED_IN || next == CANCELLED || next == NO_SHOW;
            case CHECKED_IN:  return next == IN_PROGRESS || next == CANCELLED || next == NO_SHOW;
            case IN_PROGRESS: return next == COMPLETED || next == NO_SHOW;
            default:          return false;
        }
    }
}
