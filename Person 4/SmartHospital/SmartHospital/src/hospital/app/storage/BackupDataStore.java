package hospital.app.storage;

import hospital.model.HospitalData;
import java.io.IOException;
import java.nio.file.*;

import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

/** Decorator: adds a .bak copy to any DataStore. FileDataStore itself stays simple. */
public class BackupDataStore implements DataStore {
    private final DataStore inner;
    private final Path file, backup;     // file = the file that inner writes
    private boolean usedBackup = false;
    private boolean fileIsTrusted = true; // false after a bad load, so a damaged file never overwrites a good backup

    public BackupDataStore(DataStore inner, Path file, Path backup) {
        this.inner = inner; this.file = file; this.backup = backup;
    }

    /** True if the last load had to use the backup. */
    public boolean usedBackup() { return usedBackup; }

    @Override
    public HospitalData load() throws StorageException {
        try {
            return inner.load();
        } catch (StorageException e) {
            if (!Files.exists(backup)) throw e;
            usedBackup = true;
            fileIsTrusted = false;
            return new FileDataStore(backup).load();
        }
    }

    @Override
    public synchronized void save(HospitalData data) throws StorageException {
        if (fileIsTrusted && Files.exists(file)) {
            try {
                Files.copy(file, backup, REPLACE_EXISTING);
            } catch (IOException e) {
                throw new StorageException("Could not write backup " + backup + ": " + e.getMessage(), e);
            }
        }
        inner.save(data);
        fileIsTrusted = true;
    }
}
