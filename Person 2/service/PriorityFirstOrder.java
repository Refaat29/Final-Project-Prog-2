package hospital.service;

import hospital.model.Appointment;
import java.util.Comparator;

/** Puts priority patients first, then compares their queue tokens. */
public final class PriorityFirstOrder implements QueueOrder {
    @Override public String name() { return "Priority first"; }

    @Override public int compare(Appointment first, Appointment second) {
        int priorityResult = Boolean.compare(second.isPriority(), first.isPriority());
        if (priorityResult != 0) return priorityResult;
        int tokenResult = Integer.compare(first.getToken(), second.getToken());
        if (tokenResult != 0) return tokenResult;
        return Comparator.comparing(Appointment::getId).compare(first, second);
    }
}
