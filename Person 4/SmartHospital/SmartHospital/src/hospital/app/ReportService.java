package hospital.app;

import hospital.model.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Reads the core lists and counts things for the dashboard and reports. Changes nothing. */
public class ReportService {
    public record DashboardStats(int patients, int appointmentsToday, int waiting, int completed,
                                 int cancelled, double revenueToday, int lowStock) {}

    private final HospitalData data;
    private final EventBus events;

    public ReportService(HospitalData data, EventBus events) { this.data = data; this.events = events; }

    public DashboardStats stats(LocalDate day) {
        synchronized (data) {
            int today = 0, waiting = 0, completed = 0, cancelled = 0, low = 0;
            for (Appointment a : data.appointments) {
                if (a.getStatus() == AppointmentStatus.CHECKED_IN) waiting++;
                if (!isOn(a.getStart(), day)) continue;
                if (a.getStatus() == AppointmentStatus.CANCELLED) cancelled++;
                else today++;
                if (a.getStatus() == AppointmentStatus.COMPLETED) completed++;
            }
            for (Medication m : data.medications) if (m.isLowStock()) low++;
            return new DashboardStats(data.patients.size(), today, waiting, completed, cancelled, revenueOn(day), low);
        }
    }

    /** One entry per day, so the chart always has `days` bars even when a day is empty. */
    public Map<LocalDate, Integer> appointmentsPerDay(LocalDate from, int days) {
        synchronized (data) {
            Map<LocalDate, Integer> result = new LinkedHashMap<>();
            for (int i = 0; i < days; i++) result.put(from.plusDays(i), 0);
            for (Appointment a : data.appointments)
                if (a.getStatus() != AppointmentStatus.CANCELLED)
                    result.computeIfPresent(a.getStart().toLocalDate(), (d, n) -> n + 1);
            return result;
        }
    }

    public Map<LocalDate, Double> revenuePerDay(LocalDate from, LocalDate to) {
        synchronized (data) {
            Map<LocalDate, Double> result = new LinkedHashMap<>();
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) result.put(d, revenueOn(d));
            return result;
        }
    }

    public Map<String, Integer> appointmentsPerDoctor(LocalDate from, LocalDate to) {
        synchronized (data) {
            Map<String, Integer> result = new LinkedHashMap<>();
            for (Appointment a : data.appointments) {
                LocalDate d = a.getStart().toLocalDate();
                if (a.getStatus() == AppointmentStatus.CANCELLED || d.isBefore(from) || d.isAfter(to)) continue;
                result.merge(doctorName(a.getDoctorId()), 1, Integer::sum);
            }
            return result;
        }
    }

    /** Rows of [time, doctor, patient, status] for one day, earliest first. */
    public List<String[]> schedule(LocalDate day) {
        synchronized (data) {
            List<Appointment> list = new ArrayList<>();
            for (Appointment a : data.appointments) if (isOn(a.getStart(), day)) list.add(a);
            list.sort(Comparator.comparing(Appointment::getStart));
            List<String[]> rows = new ArrayList<>();
            for (Appointment a : list) {
                Patient p = data.findPatient(a.getPatientId());
                rows.add(new String[]{a.getStart().format(DateTimeFormatter.ofPattern("HH:mm")),
                        doctorName(a.getDoctorId()), p == null ? a.getPatientId() : p.getName(),
                        a.getStatus().name().replace('_', ' ')});
            }
            return rows;
        }
    }

    public List<HospitalEvent> recentActivity(int n) { return events.recent(n); }

    private double revenueOn(LocalDate day) {
        double sum = 0;
        for (Invoice i : data.invoices)
            for (Payment p : i.getPayments()) if (isOn(p.getTime(), day)) sum += p.getAmount();
        return sum;
    }

    private String doctorName(String id) {
        Doctor d = data.findDoctor(id);
        return d == null ? id : d.getName();
    }

    private static boolean isOn(LocalDateTime time, LocalDate day) { return time.toLocalDate().equals(day); }
}
