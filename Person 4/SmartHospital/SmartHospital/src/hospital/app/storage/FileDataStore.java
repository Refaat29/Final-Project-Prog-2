package hospital.app.storage;

import hospital.model.HospitalData;
import java.io.*;
import java.nio.file.*;

import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

/** Saves everything in one file. Writes a .tmp file first, so a failed write never damages the old file. */
public class FileDataStore implements DataStore {
    private final Path file;

    public FileDataStore(Path file) { this.file = file; }

    @Override
    public HospitalData load() throws StorageException {
        if (!Files.exists(file)) return new HospitalData();
        // The raw stream is its own resource, so it is closed even when a damaged file makes
        // ObjectInputStream fail (Windows cannot replace a file that is still open).
        try (InputStream raw = Files.newInputStream(file);
             ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(raw))) {
            return (HospitalData) in.readObject();
        } catch (IOException | ClassNotFoundException | ClassCastException e) {
            throw new StorageException("Could not read " + file + ": " + e.getMessage(), e);
        }
    }

    @Override
    public void save(HospitalData data) throws StorageException {
        Path tmp = Path.of(file + ".tmp");
        try {
            byte[] bytes = toBytes(data);                       // copied inside the lock
            Files.write(tmp, bytes);                            // written outside the lock
            Files.move(tmp, file, REPLACE_EXISTING, ATOMIC_MOVE);
        } catch (IOException e) {
            try { Files.deleteIfExists(tmp); } catch (IOException ignored) { }
            throw new StorageException("Could not save " + file + ": " + e.getMessage(), e);
        }
    }

    private static byte[] toBytes(HospitalData data) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        synchronized (data) {
            try (ObjectOutputStream out = new ObjectOutputStream(bytes)) { out.writeObject(data); }
        }
        return bytes.toByteArray();
    }
}
