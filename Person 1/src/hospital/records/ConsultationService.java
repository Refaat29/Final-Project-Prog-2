package hospital.records;

import hospital.model.*;
import java.util.List;

/** What a doctor can do during a visit. */
public interface ConsultationService {

    List<Consultation> history(String patientId);

    List<Prescription> prescriptionsOf(String patientId);

    Result<Consultation> complete(String appointmentId, String symptoms, String vitals,
                                  String diagnosis, String notes, String tests);

    Result<Prescription> prescribe(String consultationId, String medicationId, String dosage,
                                   String frequency, String duration, String instructions,
                                   int quantity);

    List<Medication> medications();

    /** the appointment this doctor is seeing right now, or null. */
    Appointment inProgressOf(String doctorId);

    /** patient summary for the consultation screen, or null. */
    Patient patient(String id);

    /** one appointment or null (the proxy uses it to check the doctor owns it). */
    Appointment appointment(String id);

    /** one consultation or null (the proxy uses it to check the doctor owns it). */
    Consultation consultation(String id);
}