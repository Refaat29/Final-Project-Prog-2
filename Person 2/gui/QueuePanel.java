package hospital.service.gui;

import hospital.service.ClinicService;
import hospital.model.Appointment;
import hospital.model.Doctor;
import hospital.model.EventBus;
import hospital.model.Result;
import hospital.ui.ListTableModel;
import hospital.ui.Theme;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.time.Duration;
import java.time.LocalDateTime;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.TableRowSorter;

/** Queue display, check-in, call-next, and no-show controls. */
public final class QueuePanel extends JPanel {
    private final ClinicService clinic;
    private final JComboBox<DoctorChoice> doctors = new JComboBox<>();
    private final JCheckBox priority = new JCheckBox("Priority patient");
    private final JLabel waiting = new JLabel("Waiting: 0");
    private final ListTableModel<Appointment> tableModel = new ListTableModel<>(
            new String[] { "ID", "Patient", "Doctor", "Start", "Status", "Token", "Priority" },
            a -> new Object[] { a.getId(), a.getPatientId(), a.getDoctorId(), a.getStart(),
                    a.getStatus(), a.getToken(), a.isPriority() ? "Yes" : "No" });
    private final JTable table = new JTable(tableModel);

    public QueuePanel(ClinicService clinic, EventBus events) {
        this.clinic = clinic;
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        setBackground(Theme.BACKGROUND);
        add(buildTop(), BorderLayout.NORTH);
        table.setRowSorter(new TableRowSorter<>(tableModel));
        table.getColumnModel().getColumn(4).setCellRenderer(new AppointmentsPanel.StatusRenderer());
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(buildActions(), BorderLayout.SOUTH);
        doctors.addItem(new DoctorChoice(null, "All doctors"));
        for (Doctor doctor : clinic.activeDoctors())
            doctors.addItem(new DoctorChoice(doctor.getId(), doctor.getName()));
        doctors.addActionListener(e -> refresh());
        events.subscribe(event -> SwingUtilities.invokeLater(this::refresh));
        refresh();
    }

    private JPanel buildTop() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        panel.setOpaque(false);
        panel.add(new JLabel("Doctor"));
        panel.add(doctors);
        panel.add(waiting);
        panel.add(priority);
        return panel;
    }

    private JPanel buildActions() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panel.setOpaque(false);
        JButton checkIn = Theme.primaryButton("Check in selected");
        JButton callNext = Theme.primaryButton("Call next");
        JButton noShow = Theme.primaryButton("Mark no-show");
        JButton refresh = new JButton("Refresh");
        checkIn.addActionListener(e -> checkIn());
        callNext.addActionListener(e -> callNext());
        noShow.addActionListener(e -> markNoShow());
        refresh.addActionListener(e -> refresh());
        panel.add(checkIn);
        panel.add(callNext);
        panel.add(noShow);
        panel.add(refresh);
        return panel;
    }

    private void checkIn() {
        Appointment appointment = selectedAppointment();
        if (appointment == null)
            return;
        Result<Integer> result = clinic.checkIn(appointment.getId(), priority.isSelected());
        Theme.showResult(this, result, result.isOk() ? "Checked in. Token " + result.value() + "." : "");
        refresh();
    }

    private void callNext() {
        Result<Appointment> result = clinic.callNext(selectedDoctorId());
        Theme.showResult(this, result, "Patient called.");
        refresh();
    }

    private void markNoShow() {
        Appointment appointment = selectedAppointment();
        if (appointment == null)
            return;
        if (!Theme.confirm(this, "Mark appointment " + appointment.getId() + " as no-show?"))
            return;
        Theme.showResult(this, clinic.markNoShow(appointment.getId()), "Appointment marked no-show.");
        refresh();
    }

    private Appointment selectedAppointment() {
        int row = table.getSelectedRow();
        if (row < 0) {
            Theme.showResult(this, Result.fail("Select an appointment first."), "");
            return null;
        }
        return tableModel.rowAt(table.convertRowIndexToModel(row));
    }

    private String selectedDoctorId() {
        DoctorChoice choice = (DoctorChoice) doctors.getSelectedItem();
        return choice == null ? null : choice.id();
    }

    private void refresh() {
        String doctorId = selectedDoctorId();
        tableModel.setRows(clinic.schedule(doctorId, LocalDate.now(), LocalDate.now()));
        java.util.List<Appointment> queue = clinic.queue(doctorId);
        double average = queue.stream().filter(a -> a.getCheckInTime() != null)
                .mapToLong(a -> Duration.between(a.getCheckInTime(), LocalDateTime.now()).toMinutes())
                .average().orElse(0);
        waiting.setText("Waiting: " + queue.size() + "   Average wait: " + Math.round(average) + " min");
    }

    private record DoctorChoice(String id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }
}
