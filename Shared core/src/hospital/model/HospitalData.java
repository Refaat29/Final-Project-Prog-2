package hospital.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** The whole database, kept in memory and saved to one file. */
public class HospitalData implements Serializable {
    private static final long serialVersionUID = 1L;
    public final List<Patient> patients = new ArrayList<>();
    public final List<Doctor> doctors = new ArrayList<>();
    public final List<String> departments = new ArrayList<>();
    public final List<User> users = new ArrayList<>();
    public final List<Appointment> appointments = new ArrayList<>();
    public final List<Consultation> consultations = new ArrayList<>();
    public final List<Prescription> prescriptions = new ArrayList<>();
    public final List<Medication> medications = new ArrayList<>();
    public final List<Invoice> invoices = new ArrayList<>();
    private int counter = 1000;

    /** nextId("P") gives "P1001". P patient, D doctor, A appointment, C consultation, R prescription, M medication, I invoice. */
    public synchronized String nextId(String prefix) { return prefix + (++counter); }

    public Patient findPatient(String id) { for (Patient x : patients) if (x.getId().equals(id)) return x; return null; }
    public Doctor findDoctor(String id) { for (Doctor x : doctors) if (x.getId().equals(id)) return x; return null; }
    public Appointment findAppointment(String id) { for (Appointment x : appointments) if (x.getId().equals(id)) return x; return null; }
    public Consultation findConsultation(String id) { for (Consultation x : consultations) if (x.getId().equals(id)) return x; return null; }
    public Prescription findPrescription(String id) { for (Prescription x : prescriptions) if (x.getId().equals(id)) return x; return null; }
    public Medication findMedication(String id) { for (Medication x : medications) if (x.getId().equals(id)) return x; return null; }
    public Invoice findInvoice(String id) { for (Invoice x : invoices) if (x.getId().equals(id)) return x; return null; }
}
