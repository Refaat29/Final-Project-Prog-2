package hospital.service;

import hospital.model.Appointment;
import java.util.Comparator;

/** Strategy interface for changing queue ordering rules. */
public interface QueueOrder extends Comparator<Appointment> {
    String name();
}
