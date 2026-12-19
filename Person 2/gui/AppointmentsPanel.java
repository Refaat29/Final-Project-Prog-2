package hospital.service.gui;

import hospital.service.ClinicService;
import hospital.model.Appointment;
import hospital.model.Doctor;
import hospital.model.Patient;
import hospital.ui.ListTableModel;
import hospital.ui.Theme;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerDateModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

/**
 * Daily or weekly appointment view with booking, rescheduling, and
 * cancellation.
 */
public final class AppointmentsPanel extends JPanel {
    private final ClinicService clinic;
    private final String fixedDoctorId;
    private final JComboBox<PatientChoice> patients = new JComboBox<>();
    private final JComboBox<DoctorChoice> doctors = new JComboBox<>();
    private final JComboBox<String> departments = new JComboBox<>();
    private final JSpinner selectedDay = new JSpinner(new SpinnerDateModel());
    private final JTextField time = new JTextField("09:00", 6);
    private final JCheckBox weekly = new JCheckBox("Show 7 days");
    private final ListTableModel<Appointment> tableModel = new ListTableModel<>(
            new String[] { "ID", "Patient", "Doctor", "Start", "Status", "Token", "Priority" },
            a -> new Object[] { a.getId(), a.getPatientId(), a.getDoctorId(), a.getStart(),
                    a.getStatus(), a.getToken(), a.isPriority() ? "Yes" : "No" });
    private final JTable table = new JTable(tableModel);
    private final AppointmentWeekGrid weekGrid;

    public AppointmentsPanel(ClinicService clinic, String doctorId) {
        this.clinic = clinic;
        this.fixedDoctorId = doctorId;
        this.weekGrid = new AppointmentWeekGrid(clinic);
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        setBackground(Theme.BACKGROUND);
        add(buildFilters(), BorderLayout.NORTH);
        table.setRowSorter(new TableRowSorter<>(tableModel));
        table.getColumnModel().getColumn(4).setCellRenderer(new StatusRenderer());
        JSplitPane schedules = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(table), weekGrid);
        schedules.setResizeWeight(0.55);
        add(schedules, BorderLayout.CENTER);
        add(buildActions(), BorderLayout.SOUTH);
        loadPickers();
        refresh();
    }

    private JPanel buildFilters() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        panel.setOpaque(false);
        panel.add(new JLabel("Patient"));
        panel.add(patients);
        panel.add(new JLabel("Doctor"));
        panel.add(doctors);
        panel.add(new JLabel("Department"));
        panel.add(departments);
        selectedDay.setValue(java.util.Date.from(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()));
        selectedDay.setEditor(new JSpinner.DateEditor(selectedDay, "yyyy-MM-dd"));
        selectedDay.addChangeListener(e -> refresh());
        panel.add(new JLabel("Date"));
        panel.add(selectedDay);
        panel.add(new JLabel("Time (HH:mm)"));
        panel.add(time);
        weekly.addActionListener(e -> refresh());
        panel.add(weekly);
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> refresh());
        panel.add(refresh);
        return panel;
    }

    private JPanel buildActions() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panel.setOpaque(false);
        JButton book = Theme.primaryButton("Book");
        JButton move = Theme.primaryButton("Reschedule selected");
        JButton cancel = Theme.primaryButton("Cancel selected");
        book.addActionListener(e -> Theme.safely(this, this::book));
        move.addActionListener(e -> Theme.safely(this, this::reschedule));
        cancel.addActionListener(e -> Theme.safely(this, this::cancel));
        panel.add(book);
        panel.add(move);
        panel.add(cancel);
        return panel;
    }

    private void loadPickers() {
        patients.removeAllItems();
        for (Patient p : clinic.activePatients())
            patients.addItem(new PatientChoice(p.getId(), p.getName()));
        doctors.removeAllItems();
        if (fixedDoctorId == null)
            doctors.addItem(new DoctorChoice("", "All doctors"));
        for (Doctor d : clinic.activeDoctors()) {
            if (fixedDoctorId == null || fixedDoctorId.equals(d.getId()))
                doctors.addItem(new DoctorChoice(d.getId(), d.getName()));
        }
        departments.removeAllItems();
        departments.addItem("");
        for (String department : clinic.departments())
            departments.addItem(department);
    }

    private void book() {
        LocalDateTime dateTime = readStart();
        DoctorChoice doctor = (DoctorChoice) doctors.getSelectedItem();
        PatientChoice patient = (PatientChoice) patients.getSelectedItem();
        if (patient == null) {
            Theme.showResult(this, hospital.model.Result.fail("Add or select an active patient first."), "");
            return;
        }
        hospital.model.Result<Appointment> result;
        if (doctor != null && !doctor.id().isBlank())
            result = clinic.book(patient.id(), doctor.id(), dateTime);
        else
            result = clinic.bookInDepartment(patient.id(), (String) departments.getSelectedItem(), dateTime);
        Theme.showResult(this, result, "Appointment booked.");
        if (result.isOk())
            refresh();
    }

    private void reschedule() {
        Appointment selected = selectedAppointment();
        if (selected == null)
            return;
        if (!Theme.confirm(this, "Reschedule appointment " + selected.getId() + "?"))
            return;
        Theme.showResult(this, clinic.reschedule(selected.getId(), readStart()), "Appointment rescheduled.");
        refresh();
    }

    private void cancel() {
        Appointment selected = selectedAppointment();
        if (selected == null || !Theme.confirm(this, "Cancel appointment " + selected.getId() + "?"))
            return;
        Theme.showResult(this, clinic.cancel(selected.getId()), "Appointment cancelled.");
        refresh();
    }

    private LocalDate selectedDate() {
        java.util.Date value = (java.util.Date) selectedDay.getValue();
        return value.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private LocalDateTime readStart() {
        return LocalDateTime.of(selectedDate(), LocalTime.parse(time.getText().trim()));
    }

    private Appointment selectedAppointment() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            Theme.showResult(this, hospital.model.Result.fail("Select an appointment first."), "");
            return null;
        }
        return tableModel.rowAt(table.convertRowIndexToModel(viewRow));
    }

    private void refresh() {
        DoctorChoice choice = (DoctorChoice) doctors.getSelectedItem();
        String doctorId = fixedDoctorId != null ? fixedDoctorId
                : choice == null || choice.id().isBlank() ? null : choice.id();
        LocalDate day = selectedDate();
        int dayCount = weekly.isSelected() ? 7 : 1;
        List<Appointment> rows = clinic.schedule(doctorId, day, day.plusDays(dayCount - 1L));
        tableModel.setRows(rows);
        weekGrid.refresh(day, dayCount, doctorId);
    }

    static final class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        public java.awt.Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focus, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, focus, row, column);
            setOpaque(true);
            String status = String.valueOf(value);
            java.awt.Color color = status.equals("CANCELLED") || status.equals("NO_SHOW") ? Theme.DANGER
                    : status.equals("CHECKED_IN") || status.equals("COMPLETED") ? Theme.SUCCESS : Theme.WARNING;
            setForeground(selected ? table.getSelectionForeground() : java.awt.Color.WHITE);
            setBackground(selected ? table.getSelectionBackground() : color);
            setHorizontalAlignment(CENTER);
            return this;
        }
    }

    private record PatientChoice(String id, String name) {
        @Override
        public String toString() {
            return name + " (" + id + ")";
        }
    }

    private record DoctorChoice(String id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }
}
