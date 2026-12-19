package hospital.service.gui;

import hospital.service.ClinicService;
import hospital.model.Appointment;
import hospital.model.Doctor;
import hospital.ui.ListTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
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
import javax.swing.BorderFactory;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.border.EmptyBorder;

/** Time-slot rows and day columns. Empty available cells are marked FREE. */
final class AppointmentWeekGrid extends JPanel {
    private static final Color WHITE = new Color(255, 255, 251);
    private static final Color TEXT = new Color(43, 56, 49);
    private static final Color MUTED = new Color(105, 124, 113);
    private static final Color LINE = new Color(218, 230, 220);
    private static final Color PALE_GREEN = new Color(221, 242, 232);
    private final ClinicService clinic;
    private final JTable table = new JTable();
    private final JLabel hint = new JLabel("Select a doctor to show available slots.");

    AppointmentWeekGrid(ClinicService clinic) {
        this.clinic = clinic;
        setLayout(new BorderLayout(4, 4));
        setBackground(WHITE);
        setBorder(new EmptyBorder(10, 12, 10, 12));
        table.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        table.setRowHeight(31);
        table.setShowVerticalLines(false);
        table.setGridColor(LINE);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 11));
        table.getTableHeader().setBackground(new Color(248, 248, 242));
        table.getTableHeader().setForeground(MUTED);
        table.getTableHeader().setPreferredSize(new java.awt.Dimension(1, 34));
        table.setDefaultRenderer(Object.class, new SlotRenderer());
        add(hint, BorderLayout.NORTH);
        hint.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        hint.setForeground(MUTED);
        hint.setBorder(new EmptyBorder(0, 0, 8, 0));
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(LINE));
        scroll.getViewport().setBackground(WHITE);
        add(scroll, BorderLayout.CENTER);
    }

    void refresh(LocalDate firstDay, int dayCount, List<Doctor> doctors) {
        List<Appointment> appointments = new ArrayList<>();
        for (Doctor doctor : doctors)
            appointments.addAll(clinic.schedule(doctor.getId(), firstDay, firstDay.plusDays(dayCount - 1L)));

        Set<LocalTime> times = new LinkedHashSet<>();
        Set<LocalDateTime> freeSlots = new LinkedHashSet<>();
        for (Doctor doctor : doctors) {
            for (int day = 0; day < dayCount; day++) {
                for (LocalDateTime slot : clinic.freeSlots(doctor.getId(), firstDay.plusDays(day))) {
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
        hint.setText(doctors.isEmpty()
                ? "No active doctors match this selection."
                : doctors.size() == 1
                        ? "FREE means " + doctors.get(0).getName() + " is available."
                        : "FREE means at least one matching doctor is available.");
    }
    private record GridRow(Object[] cells) {
    }

    private static final class SlotRenderer extends DefaultTableCellRenderer {
        @Override
        public java.awt.Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focus, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, focus, row, column);
            setOpaque(true);
            String text = String.valueOf(value);
            setHorizontalAlignment(CENTER);
            if ("FREE".equals(text)) {
                setBackground(PALE_GREEN);
                setForeground(new Color(27, 105, 83));
                setFont(getFont().deriveFont(Font.BOLD));
            } else {
                setBackground(WHITE);
                setForeground(TEXT);
                setFont(getFont().deriveFont(Font.PLAIN));
            }
            return this;
        }
    }
}
