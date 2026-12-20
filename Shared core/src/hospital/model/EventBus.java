package hospital.model;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Observer: services publish, screens and the autosaver listen. */
public class EventBus {
    private final List<HospitalListener> listeners = new CopyOnWriteArrayList<>();
    private final Deque<HospitalEvent> recent = new ArrayDeque<>();

    public void subscribe(HospitalListener l) { listeners.add(l); }
    public void unsubscribe(HospitalListener l) { listeners.remove(l); }

    public void publish(String type, String message) {
        HospitalEvent e = new HospitalEvent(type, message, LocalDateTime.now());
        synchronized (recent) {
            recent.addFirst(e);
            if (recent.size() > 50) recent.removeLast();
        }
        for (HospitalListener l : listeners) l.onEvent(e);
    }

    public List<HospitalEvent> recent(int n) {
        synchronized (recent) { return recent.stream().limit(n).toList(); }
    }
}
