package hospital.service;

import hospital.model.Appointment;
import java.util.Comparator;

public interface QueueOrder extends Comparator<Appointment> {
    String name();
}
