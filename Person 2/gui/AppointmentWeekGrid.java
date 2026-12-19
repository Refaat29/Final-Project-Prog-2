package hospital.service.gui;

import hospital.service.ClinicService;
import hospital.model.Appointment;
import hospital.ui.ListTableModel;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;

/** Time-slot rows and day columns. Empty available cells are marked FREE. */
final class AppointmentWeekGrid extends JPanel {
    private final ClinicService clinic;
    private final JTable table = new JTable();
    private final JLabel hint = new JLabel("Select a doctor to show available slots.");

    AppointmentWeekGrid(ClinicService clinic) {
        this.clinic = clinic;
        setLayout(new BorderLayout(4, 4));
        add(hint, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
    }

    void refresh(LocalDate firstDay, int dayCount, String doctorId) {
        List<Appointment> appointments = doctorId == null ? List.of()
                : clinic.schedule(doctorId, firstDay, firstDay.plusDays(dayCount - 1L));
        Set<LocalTime> times = new LinkedHashSet<>();
        Set<LocalDateTime> freeSlots = new LinkedHashSet<>();
        if (doctorId != null) {
            for (int day = 0; day < dayCount; day++) {
                for (LocalDateTime slot : clinic.freeSlots(doctorId, firstDay.plusDays(day))) {
                    times.add(slot.toLocalTime());
                    freeSlots.add(slot);
                }
            }
        }
        for (Appointment appointment : appointments)
            times.add(appointment.getStart().toLocalTime());
        List<LocalTime> sortedTimes = new ArrayList<>(times);
        sortedTimes.sort(Comparator.naturalOrder());

        String[] columns = new String[dayCount + 1];
        columns[0] = "Time";
        DateTimeFormatter dayFormat = DateTimeFormatter.ofPattern("EEE, MMM d");
        for (int day = 0; day < dayCount; day++)
            columns[day + 1] = firstDay.plusDays(day).format(dayFormat);

        List<GridRow> rows = new ArrayList<>();
        for (LocalTime time : sortedTimes) {
            Object[] cells = new Object[columns.length];
            cells[0] = time.toString();
            for (int day = 0; day < dayCount; day++) {
                LocalDate date = firstDay.plusDays(day);
                LocalDateTime slot = LocalDateTime.of(date, time);
                List<Appointment> inSlot = appointments.stream().filter(a -> a.getStart().equals(slot)).toList();
                if (!inSlot.isEmpty()) {
                    cells[day + 1] = inSlot.stream().map(a -> a.getId() + "  " + a.getStatus())
                            .reduce((a, b) -> a + ", " + b).orElse("");
                } else if (freeSlots.contains(slot)) {
                    cells[day + 1] = "FREE";
                } else {
                    cells[day + 1] = "—";
                }
            }
            rows.add(new GridRow(cells));
        }
        ListTableModel<GridRow> model = new ListTableModel<>(columns, GridRow::cells);
        model.setRows(rows);
        table.setModel(model);
        hint.setText(
                doctorId == null ? "Choose a doctor to see free slots; booked visits are shown in the appointment list."
                        : "Time slots for " + dayCount + " day(s): FREE means the doctor is available.");
    }

    private record GridRow(Object[] cells) {
    }
}
