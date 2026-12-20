package hospital.service.gui;

import hospital.service.ClinicService;
import hospital.service.ArrivalOrder;
import hospital.service.PriorityFirstOrder;
import hospital.service.QueueOrder;
import hospital.model.Appointment;
import hospital.model.Doctor;
import hospital.model.EventBus;
import hospital.model.Result;
import hospital.ui.ListTableModel;
import hospital.ui.Theme;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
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
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableRowSorter;
import javax.swing.border.EmptyBorder;

public final class QueuePanel extends JPanel {
    private static final Color ACCENT = new Color(28, 157, 136);
    private static final Color BACKGROUND = new Color(244, 247, 241);
    private static final Color WHITE = new Color(255, 255, 251);
    private static final Color TEXT = new Color(43, 56, 49);
    private static final Color MUTED = new Color(105, 124, 113);
    private static final Color LINE = new Color(218, 230, 220);
    private static final Color PALE_GREEN = new Color(221, 242, 232);
    private final ClinicService clinic;
    private final JComboBox<DoctorChoice> doctors = new JComboBox<>();
    private final JComboBox<String> queueOrder = new JComboBox<>(new String[] {
            "Priority first", "Arrival time" });
    private String activeQueueOrder = "Priority first";
    private boolean updatingQueueOrder;
    private final JCheckBox priority = new JCheckBox("Mark selected patient as priority");
    private final JTextField search = new JTextField(18);
    private final JLabel waiting = new JLabel("0");
    private final JLabel priorityWaiting = new JLabel("0");
    private final JLabel averageWait = new JLabel("0 min");
    private final ListTableModel<Appointment> tableModel = new ListTableModel<>(
            new String[] { "ID", "Patient", "Doctor", "Start", "Status", "Token", "Priority" },
            a -> new Object[] { a.getId(), patientName(a.getPatientId()), doctorName(a.getDoctorId()), a.getStart(),
                    a.getStatus(), a.getToken(), a.isPriority() ? "Yes" : "No" });
    private final JTable table = new JTable(tableModel);

    public QueuePanel(ClinicService clinic, EventBus events) {
        this.clinic = clinic;
        setLayout(new BorderLayout(10, 10));
        setBorder(new EmptyBorder(22, 26, 20, 26));
        setBackground(BACKGROUND);
        add(buildTopArea(), BorderLayout.NORTH);
        TableRowSorter<ListTableModel<Appointment>> sorter = new TableRowSorter<>(tableModel);
        table.setRowSorter(sorter);
        search.getDocument().addDocumentListener(new DocumentListener() {
            private void applyFilter() {
                String text = search.getText().trim();
                sorter.setRowFilter(text.isEmpty() ? null
                        : RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(text)));
            }
            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });
        table.getColumnModel().getColumn(4).setCellRenderer(new AppointmentsPanel.StatusRenderer());
        styleTable(table);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                Appointment selected = selectedAppointmentOrNull();
                priority.setSelected(selected != null && selected.isPriority());
            }
        });
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(LINE));
        scroll.getViewport().setBackground(WHITE);
        add(scroll, BorderLayout.CENTER);
        add(buildActions(), BorderLayout.SOUTH);
        loadDoctors();
        doctors.addActionListener(e -> { if (!reloadingDoctors) refresh(); });
        // Doctors can be added on other screens, so reload the list every time this screen is shown.
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentShown(java.awt.event.ComponentEvent e) {
                Object selected = doctors.getSelectedItem();
                reloadingDoctors = true;
                try { loadDoctors(); doctors.setSelectedItem(selected); } finally { reloadingDoctors = false; }
                refresh();
            }
        });
        queueOrder.addActionListener(e -> Theme.safely(this, this::changeQueueOrder));
        events.subscribe(event -> SwingUtilities.invokeLater(this::refresh));
        refresh();
    }

    private JPanel buildTopArea() {
        JPanel area = new JPanel(new BorderLayout(0, 13));
        area.setOpaque(false);
        JPanel heading = new JPanel(new BorderLayout(16, 0));
        heading.setOpaque(false);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new javax.swing.BoxLayout(titles, javax.swing.BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Live patient queue");
        title.setAlignmentX(LEFT_ALIGNMENT);
        title.setFont(new Font("Segoe UI", Font.BOLD, 23));
        title.setForeground(TEXT);
        JLabel subtitle = new JLabel("Choose whether priority or arrival time determines the next patient.");
        subtitle.setAlignmentX(LEFT_ALIGNMENT);
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        subtitle.setForeground(MUTED);
        subtitle.setBorder(new EmptyBorder(4, 0, 0, 0));
        titles.add(title);
        titles.add(subtitle);
        search.setToolTipText("Search patient, doctor, appointment ID, status, or token");
        search.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        search.setPreferredSize(new Dimension(220, 32));
        search.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),
                new EmptyBorder(6, 8, 6, 8)));
        JPanel searchBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        searchBox.setOpaque(false);
        JLabel find = new JLabel("Search appointments");
        find.setFont(new Font("Segoe UI", Font.BOLD, 12));
        find.setForeground(MUTED);
        searchBox.add(find);
        searchBox.add(search);
        heading.add(titles, BorderLayout.WEST);
        heading.add(searchBox, BorderLayout.EAST);
        area.add(heading, BorderLayout.NORTH);

        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 7));
        panel.setBackground(WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),
                new EmptyBorder(8, 10, 8, 10)));
        doctors.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        doctors.setPreferredSize(new Dimension(190, 30));
        JLabel doctorLabel = new JLabel("Filter by doctor");
        doctorLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        doctorLabel.setForeground(MUTED);
        panel.add(doctorLabel);
        panel.add(doctors);
        JLabel orderLabel = new JLabel("Queue order");
        orderLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        orderLabel.setForeground(MUTED);
        queueOrder.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        queueOrder.setPreferredSize(new Dimension(150, 30));
        queueOrder.setToolTipText("Choose priority-first or arrival-time ordering.");
        panel.add(orderLabel);
        panel.add(queueOrder);
        panel.add(metricCard("Waiting", waiting));
        panel.add(metricCard("Priority", priorityWaiting));
        panel.add(metricCard("Average wait", averageWait));
        area.add(panel, BorderLayout.CENTER);
        return area;
    }

    private JPanel metricCard(String caption, JLabel value) {
        JPanel card = new JPanel(new BorderLayout(6, 1));
        card.setBackground(new Color(248, 250, 246));
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),
                new EmptyBorder(5, 9, 5, 9)));
        JLabel label = new JLabel(caption);
        label.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        label.setForeground(MUTED);
        value.setFont(new Font("Segoe UI", Font.BOLD, 13));
        value.setForeground(new Color(27, 105, 83));
        card.add(label, BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        card.setPreferredSize(new Dimension(132, 48));
        return card;
    }

    private void changeQueueOrder() {
        if (updatingQueueOrder) return;
        String selected = (String) queueOrder.getSelectedItem();
        QueueOrder order = "Arrival time".equals(selected)
                ? new ArrivalOrder() : new PriorityFirstOrder();
        Result<Void> result = clinic.setQueueOrder(order);
        Theme.showResult(this, result, "Queue order changed to " + order.name() + ".");
        if (result.isOk()) {
            activeQueueOrder = selected;
        } else {
            updatingQueueOrder = true;
            queueOrder.setSelectedItem(activeQueueOrder);
            updatingQueueOrder = false;
        }
    }

    private JPanel buildActions() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 9));
        panel.setBackground(WHITE);
        panel.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, LINE));
        JButton checkIn = actionButton("Check in selected", false);
        JButton callNext = actionButton("Call next patient", true);
        JButton noShow = actionButton("Mark no-show", false);
        JButton refresh = actionButton("Refresh", false);
        priority.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        priority.setForeground(TEXT);
        priority.setOpaque(false);
        JLabel checkInHint = new JLabel("Check-in:");
        checkInHint.setFont(new Font("Segoe UI", Font.BOLD, 12));
        checkInHint.setForeground(MUTED);
        panel.add(checkInHint);
        panel.add(priority);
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

    private JButton actionButton(String text, boolean primary) {
        JButton button = new JButton(text);
        button.setFont(new Font("Segoe UI", Font.BOLD, 13));
        button.setForeground(primary ? WHITE : TEXT);
        button.setBackground(primary ? ACCENT : new Color(247, 249, 244));
        button.setOpaque(true);
        button.setContentAreaFilled(true);
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(primary ? ACCENT : new Color(196, 214, 200)),
                new EmptyBorder(8, 13, 8, 13)));
        button.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        return button;
    }

    private void styleTable(JTable target) {
        target.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        target.setRowHeight(36);
        target.setShowVerticalLines(false);
        target.setGridColor(LINE);
        target.setSelectionBackground(PALE_GREEN);
        target.setSelectionForeground(TEXT);
        target.setFillsViewportHeight(true);
        target.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 11));
        target.getTableHeader().setBackground(new Color(248, 248, 242));
        target.getTableHeader().setForeground(MUTED);
        target.getTableHeader().setPreferredSize(new Dimension(1, 38));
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

    private Appointment selectedAppointmentOrNull() {
        int row = table.getSelectedRow();
        return row < 0 ? null : tableModel.rowAt(table.convertRowIndexToModel(row));
    }

    private String selectedDoctorId() {
        DoctorChoice choice = (DoctorChoice) doctors.getSelectedItem();
        return choice == null ? null : choice.id();
    }

    private String patientName(String id) {
        return clinic.activePatients().stream().filter(p -> p.getId().equals(id))
                .map(hospital.model.Patient::getName).findFirst().orElse(id);
    }

    private String doctorName(String id) {
        return clinic.activeDoctors().stream().filter(d -> d.getId().equals(id))
                .map(Doctor::getName).findFirst().orElse(id);
    }

    private boolean reloadingDoctors;

    private void loadDoctors() {
        doctors.removeAllItems();
        doctors.addItem(new DoctorChoice(null, "All doctors"));
        for (Doctor doctor : clinic.activeDoctors())
            doctors.addItem(new DoctorChoice(doctor.getId(), doctor.getName()));
    }

    private void refresh() {
        String doctorId = selectedDoctorId();
        java.util.List<Appointment> schedule = clinic.schedule(doctorId, LocalDate.now(), LocalDate.now());
        java.util.List<Appointment> waitingQueue = clinic.queue(doctorId);
        java.util.List<Appointment> rows = new java.util.ArrayList<>();

        for (Appointment waitingAppointment : waitingQueue) {
            boolean scheduledToday = schedule.stream()
                    .anyMatch(appointment -> appointment.getId().equals(waitingAppointment.getId()));
            if (scheduledToday) rows.add(waitingAppointment);
        }

        for (Appointment appointment : schedule) {
            boolean alreadyAdded = rows.stream()
                    .anyMatch(waitingAppointment -> waitingAppointment.getId().equals(appointment.getId()));
            if (!alreadyAdded) rows.add(appointment);
        }

        tableModel.setRows(rows);
        double average = waitingQueue.stream().filter(a -> a.getCheckInTime() != null)
                .mapToLong(a -> Duration.between(a.getCheckInTime(), LocalDateTime.now()).toMinutes())
                .average().orElse(0);
        long priorityCount = waitingQueue.stream().filter(Appointment::isPriority).count();
        waiting.setText(String.valueOf(waitingQueue.size()));
        priorityWaiting.setText(String.valueOf(priorityCount));
        averageWait.setText(Math.round(average) + " min");
    }
    private record DoctorChoice(String id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }
}
