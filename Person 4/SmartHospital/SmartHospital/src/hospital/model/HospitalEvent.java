package hospital.model;

import java.time.LocalDateTime;

/** type: PATIENT, APPOINTMENT, QUEUE, CONSULTATION, PHARMACY, BILLING, USER, SAVE_FAILED */
public record HospitalEvent(String type, String message, LocalDateTime time) {}
