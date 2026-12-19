package hospital.app.storage;

import hospital.model.EventBus;
import hospital.model.HospitalData;
import hospital.model.HospitalEvent;
import hospital.model.HospitalListener;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Observer: saves after every event on one background thread, so screens never freeze. */
public class AutoSaver implements HospitalListener {
    private static final int RETRY_SECONDS = 5;

    private final HospitalData data;
    private final DataStore store;
    private final EventBus events;
    private final AtomicBoolean saveQueued = new AtomicBoolean(false);
    private final ScheduledThreadPoolExecutor worker = new ScheduledThreadPoolExecutor(1, r -> {
        Thread t = new Thread(r, "auto-saver");
        t.setDaemon(true);
        return t;
    });

    public AutoSaver(HospitalData data, DataStore store, EventBus events) {
        this.data = data; this.store = store; this.events = events;
        worker.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
    }

    @Override
    public void onEvent(HospitalEvent e) {
        if (e.type().equals("SAVE_FAILED")) return;           // do not save because of our own failure notice
        if (saveQueued.compareAndSet(false, true)) worker.execute(this::saveNow);
    }

    /** Saves now. On failure tells everyone (status bar) and tries again later; the data stays in memory. */
    public void saveNow() {
        saveQueued.set(false);
        try {
            store.save(data);
        } catch (StorageException ex) {
            events.publish("SAVE_FAILED", "Couldn't save, retrying: " + ex.getMessage());
            if (!worker.isShutdown()) worker.schedule(this::saveNow, RETRY_SECONDS, TimeUnit.SECONDS);
        }
    }

    /** Waits for the queued save, then saves once more so nothing is lost on exit. */
    public void close() {
        worker.shutdown();
        try { worker.awaitTermination(10, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        saveNow();
    }
}
