package hospital.service;

import hospital.model.Appointment;
import java.time.LocalDateTime;
import java.util.Comparator;

/** Serves checked-in patients in the order they arrived. */
public final class ArrivalOrder implements QueueOrder {
    @Override public String name() { return "Arrival time"; }

    @Override public int compare(Appointment first, Appointment second) {
        LocalDateTime firstTime = first.getCheckInTime();
        LocalDateTime secondTime = second.getCheckInTime();
        if (firstTime == null && secondTime != null) return -1;
        if (firstTime != null && secondTime == null) return 1;
        if (firstTime != null) {
            int timeResult = firstTime.compareTo(secondTime);
            if (timeResult != 0) return timeResult;
        }
        int tokenResult = Integer.compare(first.getToken(), second.getToken());
        return tokenResult != 0 ? tokenResult : Comparator.comparing(Appointment::getId).compare(first, second);
    }
}
