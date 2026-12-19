package hospital.app.storage;

import hospital.model.HospitalData;

public interface DataStore {
    HospitalData load() throws StorageException;
    void save(HospitalData data) throws StorageException;
}
