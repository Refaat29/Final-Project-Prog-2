package hospital.app.storage;

/** The project's only custom exception: real storage failures (missing, locked, corrupt, disk full). */
public class StorageException extends Exception {
    public StorageException(String message, Throwable cause) { super(message, cause); }
}
