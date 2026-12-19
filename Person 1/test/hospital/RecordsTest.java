package hospital;

import hospital.model.*;
import hospital.records.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public class RecordsTest {

    static int passed = 0;

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("FAILED: " + what);
        passed++;
        System.out.println("ok " + what);
    }

    public static void main(String[] args) throws Exception {
        // Liskov: the same checks run on the real service and on the proxy.
        recordsChecks(new RecordsManager(new HospitalData(), new EventBus()), "manager: ");
        User admin = new User("admin", "x", "Admin", Role.ADMIN, null);
        recordsChecks(new RecordsProxy(new RecordsManager(new HospitalData(), new EventBus()), admin), "proxy: ");
        consultationChecks();
        permissionChecks();
        System.out.println("RecordsTest: all " + passed + " checks passed");
    }

    static void recordsChecks(RecordsService s, String t) {
        LocalDate dob = LocalDate.of(2000, 1, 1);

        // departments
        check(s.addDepartment("Cardiology").isOk(), t + "add department");
        check(!s.addDepartment("cardiology").isOk(), t + "duplicate department refused (case-insensitive)");
        check(!s.addDepartment("   ").isOk(), t + "empty department refused");

        // patients: normal
        Result<Patient> ali = s.addPatient("Ali", "01012345678", "Alex", dob, "");
        check(ali.isOk(), t + "normal patient registration");
        String id = ali.value().getId();

        // patients: invalid
        check(!s.addPatient("", "01112345678", "", dob, "").isOk(), t + "empty name refused");
        check(!s.addPatient("X", "", "", dob, "").isOk(), t + "empty phone refused");
        check(!s.addPatient("X", "0101234567", "", dob, "").isOk(), t + "boundary: 10-digit phone refused");
        check(!s.addPatient("X", "010123456789", "", dob, "").isOk(), t + "boundary: 12-digit phone refused");
        check(!s.addPatient("X", "01312345678", "", dob, "").isOk(), t + "phone with wrong prefix refused");
        check(!s.addPatient("X", "01012345678", "", dob, "").isOk(), t + "duplicate phone refused");
        check(!s.addPatient("X", "01212345678", "", null, "").isOk(), t + "null birth date refused");
        check(!s.addPatient("X", "01212345678", "", LocalDate.now().plusDays(1), "").isOk(),
                t + "boundary: birth date tomorrow refused");

        // patients: boundary ok
        check(s.addPatient("Newborn", "01212345678", "", LocalDate.now(), "").isOk(),
                t + "boundary: birth date today accepted");
        check(s.addPatient("Sara", "01512345678", "", dob, "").isOk(), t + "second valid patient");

        // update
        check(s.updatePatient(id, "Ali Hassan", "01012345678", "Alex", dob, "").isOk(),
                t + "update keeps own phone");
        check(!s.updatePatient(id, "Ali Hassan", "01512345678", "Alex", dob, "").isOk(),
                t + "update to another patient's phone refused");
        check(!s.updatePatient("P0", "A", "01012345678", "", dob, "").isOk(), t + "update unknown patient refused");

        // search
        check(s.searchPatients("hassan", true).size() == 1, t + "search by name, case-insensitive");
        check(s.searchPatients("0101234", true).size() == 1, t + "search by phone");
        check(s.searchPatients(id.toLowerCase(), true).size() == 1, t + "search by id");
        check(s.searchPatients("", true).size() == 3, t + "empty search lists everyone");

        // deactivate
        check(s.setPatientActive(id, false).isOk(), t + "deactivate patient");
        check(s.searchPatients("hassan", true).isEmpty(), t + "inactive patient hidden from active-only search");
        check(s.searchPatients("hassan", false).size() == 1, t + "inactive patient still found when not filtering");
        check(!s.setPatientActive("P0", false).isOk(), t + "deactivate unknown patient refused");

        // doctors
        LocalTime nine = LocalTime.of(9, 0), five = LocalTime.of(17, 0);
        Result<Doctor> doc = s.addDoctor("Dr Sara", "Cardiology", "Heart", nine, five, 30, 300);
        check(doc.isOk(), t + "normal doctor");
        check(s.addDoctor("D2", "Cardiology", "Heart", nine, five, 10, 0).isOk(), t + "boundary: slot 10 and fee 0 accepted");
        check(s.addDoctor("D3", "Cardiology", "Heart", nine, five, 60, 0).isOk(), t + "boundary: slot 60 accepted");
        check(!s.addDoctor("D4", "Cardiology", "Heart", nine, five, 9, 0).isOk(), t + "boundary: slot 9 refused");
        check(!s.addDoctor("D4", "Cardiology", "Heart", nine, five, 61, 0).isOk(), t + "boundary: slot 61 refused");
        check(!s.addDoctor("D4", "Cardiology", "Heart", nine, five, 30, -1).isOk(), t + "negative fee refused");
        check(!s.addDoctor("D4", "Cardiology", "Heart", nine, five, 30, Double.NaN).isOk(), t + "NaN fee refused");
        check(!s.addDoctor("D4", "Cardiology", "Heart", nine, nine, 30, 0).isOk(), t + "boundary: start equals end refused");
        check(!s.addDoctor("D4", "Cardiology", "Heart", five, nine, 30, 0).isOk(), t + "start after end refused");
        check(!s.addDoctor("D4", "Surgery", "Heart", nine, five, 30, 0).isOk(), t + "unknown department refused");
        check(!s.addDoctor("", "Cardiology", "Heart", nine, five, 30, 0).isOk(), t + "empty doctor name refused");
        check(!s.addDoctor("D4", "Cardiology", " ", nine, five, 30, 0).isOk(), t + "empty specialty refused");
        check(s.doctors(false).size() == 3, t + "only valid doctors were stored");
        check(s.doctorsIn("cardiology").size() == 3, t + "doctorsIn is case-insensitive");
        check(s.setDoctorActive(doc.value().getId(), false).isOk(), t + "deactivate doctor");
        check(s.doctors(true).size() == 2, t + "inactive doctor hidden from active list");
        check(s.updateDoctor(doc.value().getId(), "Dr Sara K", "Cardiology", "Heart", nine, five, 20, 350).isOk(),
                t + "update doctor");
    }

    static void consultationChecks() {
        HospitalData d = new HospitalData();
        ConsultationService cs = new ConsultationManager(d, new EventBus());
        Patient p = new Patient(d.nextId("P"), "Ali", "01012345678", "Alex", LocalDate.of(2000, 1, 1), "");
        Doctor doc = new Doctor(d.nextId("D"), "Dr Sara", "Cardiology", "Heart",
                LocalTime.of(9, 0), LocalTime.of(17, 0), 30, 300);
        Medication med = new Medication(d.nextId("M"), "Paracetamol", 100, 10, 15);
        Appointment booked = new Appointment(d.nextId("A"), p.getId(), doc.getId(), LocalDateTime.of(2030, 1, 5, 10, 0));
        Appointment going = new Appointment(d.nextId("A"), p.getId(), doc.getId(), LocalDateTime.of(2030, 1, 5, 10, 30));
        going.setStatus(AppointmentStatus.IN_PROGRESS);
        d.patients.add(p);
        d.doctors.add(doc);
        d.medications.add(med);
        d.appointments.add(booked);
        d.appointments.add(going);

        check(cs.inProgressOf(doc.getId()) == going, "inProgressOf finds the appointment being seen");
        check(!cs.complete(booked.getId(), "cough", "", "flu", "", "").isOk(), "cannot complete a BOOKED appointment");
        check(!cs.complete("A0", "cough", "", "flu", "", "").isOk(), "unknown appointment refused");
        check(!cs.complete(going.getId(), "", "", "flu", "", "").isOk(), "missing symptoms refused");
        check(!cs.complete(going.getId(), "cough", "", " ", "", "").isOk(), "missing diagnosis refused");
        check(going.getStatus() == AppointmentStatus.IN_PROGRESS, "failed completion leaves the appointment unchanged");
        check(d.consultations.isEmpty(), "failed completion creates no consultation");

        Result<Consultation> c = cs.complete(going.getId(), "cough", "BP 120/80", "flu", "", "");
        check(c.isOk(), "normal completion");
        check(going.getStatus() == AppointmentStatus.COMPLETED, "appointment becomes COMPLETED");
        check(!cs.complete(going.getId(), "cough", "", "flu", "", "").isOk(), "cannot complete twice");
        check(cs.inProgressOf(doc.getId()) == null, "nothing in progress afterwards");
        check(cs.history(p.getId()).size() == 1, "history lists the visit");

        String cid = c.value().getId();
        check(!cs.prescribe(cid, med.getId(), "500 mg", "3x daily", "5 days", "", 0).isOk(), "boundary: quantity 0 refused");
        check(!cs.prescribe(cid, med.getId(), "500 mg", "3x daily", "5 days", "", 101).isOk(), "boundary: quantity 101 refused");
        check(!cs.prescribe(cid, med.getId(), "", "3x daily", "5 days", "", 5).isOk(), "missing dosage refused");
        check(!cs.prescribe(cid, med.getId(), "500 mg", "", "5 days", "", 5).isOk(), "missing frequency refused");
        check(!cs.prescribe(cid, "M0", "500 mg", "3x daily", "5 days", "", 5).isOk(), "unknown medication refused");
        check(!cs.prescribe("C0", med.getId(), "500 mg", "3x daily", "5 days", "", 5).isOk(), "unknown consultation refused");
        check(cs.prescribe(cid, med.getId(), "500 mg", "3x daily", "5 days", "", 1).isOk(), "boundary: quantity 1 accepted");
        check(cs.prescribe(cid, med.getId(), "500 mg", "3x daily", "5 days", "", 100).isOk(), "boundary: quantity 100 accepted");
        check(cs.prescriptionsOf(p.getId()).size() == 2, "both prescriptions stored, failed ones are not");
    }

    static void permissionChecks() {
        HospitalData d = new HospitalData();
        EventBus bus = new EventBus();
        RecordsService records = new RecordsManager(d, bus);
        ConsultationService consult = new ConsultationManager(d, bus);

        Patient p = new Patient(d.nextId("P"), "Ali", "01012345678", "Alex", LocalDate.of(2000, 1, 1), "");
        Doctor doc = new Doctor(d.nextId("D"), "Dr Sara", "Cardiology", "Heart",
                LocalTime.of(9, 0), LocalTime.of(17, 0), 30, 300);
        Appointment going = new Appointment(d.nextId("A"), p.getId(), doc.getId(), LocalDateTime.of(2030, 1, 5, 10, 0));
        going.setStatus(AppointmentStatus.IN_PROGRESS);
        d.patients.add(p);
        d.doctors.add(doc);
        d.appointments.add(going);

        User reception = new User("rec", "x", "Reception", Role.RECEPTIONIST, null);
        User doctor = new User("doc", "x", "Dr Sara", Role.DOCTOR, doc.getId());
        User pharmacist = new User("ph", "x", "Pharmacist", Role.PHARMACIST, null);
        User inactive = new User("old", "x", "Old admin", Role.ADMIN, null);
        inactive.setActive(false);

        ConsultationService recCons = new ConsultationProxy(consult, reception);
        check(!recCons.complete(going.getId(), "cough", "", "flu", "", "").isOk(),
                "receptionist cannot complete a consultation (unauthorized)");
        check(going.getStatus() == AppointmentStatus.IN_PROGRESS, "refused call changed nothing");
        check(!recCons.prescribe("C1001", "M1", "a", "b", "", "", 1).isOk(), "receptionist cannot prescribe");

        ConsultationService docCons = new ConsultationProxy(consult, doctor);
        check(docCons.complete(going.getId(), "cough", "", "flu", "", "").isOk(), "doctor can complete a consultation");

        RecordsService recRecords = new RecordsProxy(records, reception);
        check(recRecords.addPatient("Sara", "01512345678", "", LocalDate.of(1990, 5, 5), "").isOk(),
                "receptionist can register patients");
        check(!recRecords.addDepartment("Surgery").isOk(), "receptionist cannot add departments");
        check(!recRecords.addDoctor("D", "Cardiology", "Heart", LocalTime.of(9, 0), LocalTime.of(17, 0), 30, 0).isOk(),
                "receptionist cannot add doctors");

        RecordsService docRecords = new RecordsProxy(records, doctor);
        check(!docRecords.addPatient("Omar", "01112345678", "", LocalDate.of(1990, 5, 5), "").isOk(),
                "doctor cannot register patients");
        check(docRecords.searchPatients("", true).size() == 2, "doctor can view records");

        RecordsService phRecords = new RecordsProxy(records, pharmacist);
        check(phRecords.searchPatients("", true).isEmpty(), "pharmacist sees no patient records");
        check(!new RecordsProxy(records, inactive).addPatient("Z", "01112345679", "", LocalDate.of(1990, 5, 5), "").isOk(),
                "inactive user is refused");
        check(!new RecordsProxy(records, null).addPatient("Z", "01112345679", "", LocalDate.of(1990, 5, 5), "").isOk(),
                "no user is refused");
    }
}