package hospital;

import hospital.service.ArrivalOrder;
import hospital.service.ClinicManager;
import hospital.service.ClinicProxy;
import hospital.service.ClinicService;
import hospital.service.PriorityFirstOrder;
import hospital.model.Appointment;
import hospital.model.AppointmentStatus;
import hospital.model.Doctor;
import hospital.model.EventBus;
import hospital.model.HospitalData;
import hospital.model.Patient;
import hospital.model.Role;
import hospital.model.User;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Plain-main checks for Person 2's booking and queue rules. */
public final class ClinicTest {
    private static int passed;

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError("FAILED: " + name);
        passed++;
        System.out.println("ok  " + name);
    }

    public static void main(String[] args) {
        HospitalData data = new HospitalData();
        Patient patient = new Patient(data.nextId("P"), "Ali", "01012345678", "Alexandria",
                LocalDate.of(2000, 1, 1), "");
        Doctor doctor = new Doctor(data.nextId("D"), "Dr Sara", "Cardiology", "Heart",
                LocalTime.of(9, 0), LocalTime.of(17, 0), 30, 300);
        data.patients.add(patient);
        data.doctors.add(doctor);
        data.departments.add("Cardiology");
        ClinicService clinic = new ClinicManager(data, new EventBus());
        LocalDateTime slot = LocalDateTime.of(2030, 1, 5, 10, 0);

        check(clinic.book(patient.getId(), doctor.getId(), slot).isOk(), "normal booking succeeds");
        check(!clinic.book(patient.getId(), doctor.getId(), slot).isOk(), "double booking is rejected");
        check(!clinic.book("missing", doctor.getId(), slot.plusDays(1)).isOk(), "missing patient is rejected");
        check(!clinic.book(patient.getId(), doctor.getId(), slot.withHour(17)).isOk(), "slot ending after working hours is rejected");
        check(!clinic.bookInDepartment(patient.getId(), "Unknown", slot.plusDays(1)).isOk(), "unknown department is rejected");

        Appointment completed = new Appointment(data.nextId("A"), patient.getId(), doctor.getId(), slot.plusDays(2));
        completed.setStatus(AppointmentStatus.COMPLETED);
        data.appointments.add(completed);
        check(!clinic.cancel(completed.getId()).isOk(), "completed appointment cannot be cancelled");

        Appointment first = clinic.book(patient.getId(), doctor.getId(), slot.plusDays(3)).value();
        Appointment second = clinic.book(patient.getId(), doctor.getId(), slot.plusDays(3).plusMinutes(30)).value();
        check(clinic.checkIn(first.getId(), false).isOk(), "booked patient can check in");
        check(clinic.checkIn(second.getId(), true).isOk(), "priority patient can check in");
        check(clinic.queue(doctor.getId()).get(0).getId().equals(second.getId()), "priority strategy moves priority patient first");
        ClinicService queueProxy = new ClinicProxy(clinic,
                new User("queue-user", "hash", "Queue User", Role.RECEPTIONIST, null));
        check(queueProxy.setQueueOrder(new ArrivalOrder()).isOk(),
                "receptionist can select arrival-time ordering");
        check(clinic.queue(doctor.getId()).get(0).getId().equals(first.getId()), "arrival strategy uses check-in time");
        check(queueProxy.setQueueOrder(new PriorityFirstOrder()).isOk(),
                "receptionist can switch back to priority-first ordering");
        check(clinic.queue(doctor.getId()).get(0).getId().equals(second.getId()),
                "priority-first order works after switching back");
        check(clinic.callNext(doctor.getId()).isOk(), "next waiting patient can be called");
        check(!clinic.callNext("unknown-doctor").isOk(), "empty queue returns a clear failure");

        Appointment undoBooking = clinic.book(patient.getId(), doctor.getId(), slot.plusDays(10)).value();
        check(clinic.undo().isOk(), "undo booking succeeds");
        check(data.findAppointment(undoBooking.getId()) == null, "undo booking removes the appointment");
        Appointment undoCancellation = clinic.book(patient.getId(), doctor.getId(), slot.plusDays(11)).value();
        check(clinic.cancel(undoCancellation.getId()).isOk(), "appointment cancels before undo");
        check(clinic.undo().isOk() && undoCancellation.getStatus() == AppointmentStatus.BOOKED,
                "undo cancellation restores the old status");
        Appointment undoMove = clinic.book(patient.getId(), doctor.getId(), slot.plusDays(12)).value();
        LocalDateTime oldStart = undoMove.getStart();
        check(clinic.reschedule(undoMove.getId(), oldStart.plusHours(1)).isOk(), "appointment reschedules before undo");
        check(clinic.undo().isOk() && undoMove.getStart().equals(oldStart), "undo reschedule restores the old time");
        Appointment checkedInBooking = clinic.book(patient.getId(), doctor.getId(), slot.plusDays(13)).value();
        check(clinic.checkIn(checkedInBooking.getId(), false).isOk(), "booking checks in before guarded undo");
        check(!clinic.undo().isOk() && checkedInBooking.getStatus() == AppointmentStatus.CHECKED_IN,
                "undo refuses to remove a booking that was checked in");

        Appointment deniedCandidate = clinic.book(patient.getId(), doctor.getId(), slot.plusDays(4)).value();
        ClinicService proxy = new ClinicProxy(clinic, null);
        check(!proxy.cancel(deniedCandidate.getId()).isOk(), "proxy refuses unauthenticated changes");
        check(!proxy.setQueueOrder(new ArrivalOrder()).isOk(),
                "proxy refuses unauthenticated queue-order changes");
        check(!proxy.undo().isOk(), "proxy refuses unauthenticated undo");
        check(deniedCandidate.getStatus() == AppointmentStatus.BOOKED, "refused proxy call does not change data");

        User administrator = new User("admin", "hash", "Admin", Role.ADMIN, null);
        ClinicService allowedProxy = new ClinicProxy(clinic, administrator);
        Appointment proxyBooking = allowedProxy.book(patient.getId(), doctor.getId(), slot.plusDays(20)).value();
        check(allowedProxy.undo().isOk() && data.findAppointment(proxyBooking.getId()) == null,
                "appointment manager can undo through the proxy");

        System.out.println("Clinic checks passed: " + passed);
    }
}
