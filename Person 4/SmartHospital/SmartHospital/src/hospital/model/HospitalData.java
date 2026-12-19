package hospital.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** All saved data. Every change to it happens inside synchronized (data) { ... }. */
public class HospitalData implements Serializable {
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

    public Patient findPatient(String id) { return find(patients, x -> x.getId().equals(id)); }
    public Doctor findDoctor(String id) { return find(doctors, x -> x.getId().equals(id)); }
    public Appointment findAppointment(String id) { return find(appointments, x -> x.getId().equals(id)); }
    public Consultation findConsultation(String id) { return find(consultations, x -> x.getId().equals(id)); }
    public Prescription findPrescription(String id) { return find(prescriptions, x -> x.getId().equals(id)); }
    public Medication findMedication(String id) { return find(medications, x -> x.getId().equals(id)); }
    public Invoice findInvoice(String id) { return find(invoices, x -> x.getId().equals(id)); }

    private static <T> T find(List<T> list, Predicate<T> match) {
        for (T x : list) if (match.test(x)) return x;
        return null;
    }
}
