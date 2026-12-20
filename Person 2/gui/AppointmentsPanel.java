package hospital.service.gui;

import hospital.service.ClinicService;
import hospital.model.Appointment;
import hospital.model.Doctor;
import hospital.model.Patient;
import hospital.ui.ListTableModel;
import hospital.ui.Theme;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FlowLayout;
import java.awt.GridLayout;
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
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;
import javax.swing.border.EmptyBorder;

public final class AppointmentsPanel extends JPanel {
    private static final Color ACCENT = new Color(28, 157, 136);
    private static final Color BACKGROUND = new Color(244, 247, 241);
    private static final Color WHITE = new Color(255, 255, 251);
    private static final Color TEXT = new Color(43, 56, 49);
    private static final Color MUTED = new Color(105, 124, 113);
    private static final Color LINE = new Color(218, 230, 220);
    private static final Color PALE_GREEN = new Color(221, 242, 232);
    private final ClinicService clinic;
    private final String fixedDoctorId;
    private final JComboBox<PatientChoice> patients = new JComboBox<>();
    private final JComboBox<DoctorChoice> doctors = new JComboBox<>();
    private final JComboBox<DoctorChoice> doctorFilter = new JComboBox<>();
    private final JComboBox<String> departments = new JComboBox<>();
    private final JComboBox<String> bookingDepartment = new JComboBox<>();
    private final JSpinner selectedDay = new JSpinner(new SpinnerDateModel());

    private final JTextField time = new JTextField("09:00", 6);
    private final JTextField search = new JTextField(20);
    private final JCheckBox weekly = new JCheckBox("Show 7 days");
    private final JLabel resultCount = new JLabel("0 appointments");
    private final ListTableModel<Appointment> tableModel = new ListTableModel<>(
            new String[] { "ID", "Patient", "Doctor", "Start", "Status", "Token", "Priority" },
            a -> new Object[] { a.getId(), patientName(a.getPatientId()), doctorName(a.getDoctorId()), a.getStart(),
                    a.getStatus(), a.getToken(), a.isPriority() ? "Yes" : "No" });
    private final JTable table = new JTable(tableModel);
    private final AppointmentWeekGrid weekGrid;
    private final TableRowSorter<ListTableModel<Appointment>> sorter;
    private boolean changingScheduleFilters;
    private boolean changingBookingSelection;

    public AppointmentsPanel(ClinicService clinic, String doctorId) {
        this.clinic = clinic;
        this.fixedDoctorId = doctorId;
        this.weekGrid = new AppointmentWeekGrid(clinic);
        this.sorter = new TableRowSorter<>(tableModel);
        setLayout(new BorderLayout(14, 14));
        setBorder(new EmptyBorder(22, 26, 20, 26));
        setBackground(BACKGROUND);
        JPanel header = new JPanel(new BorderLayout(0, 12));
        header.setOpaque(false);
        header.add(buildTopArea(), BorderLayout.NORTH);
        header.add(buildBookingForm(), BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        table.setRowSorter(sorter);
        table.getColumnModel().getColumn(4).setCellRenderer(new StatusRenderer());
        styleTable(table);
        JSplitPane schedules = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(table), weekGrid);
        schedules.setResizeWeight(0.68);
        schedules.setBorder(BorderFactory.createLineBorder(LINE));
        schedules.setBackground(WHITE);
        add(schedules, BorderLayout.CENTER);
        add(buildActions(), BorderLayout.SOUTH);
        loadPickers();
        doctorFilter.addActionListener(e -> handleDoctorFilterChange());
        departments.addActionListener(e -> handleDepartmentFilterChange());
        doctors.addActionListener(e -> handleBookingDoctorChange());
        bookingDepartment.addActionListener(e -> handleBookingDepartmentChange());
        selectedDay.addChangeListener(e -> refresh());
        // Patients and doctors can be added on other screens while this one stays open,
        // so reload the drop-down lists every time this screen is shown.
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentShown(java.awt.event.ComponentEvent e) { reloadPickersKeepingSelection(); }
        });
        search.getDocument().addDocumentListener(new DocumentListener() {
            private void applyFilter() {
                String text = search.getText().trim();
                sorter.setRowFilter(text.isEmpty() ? null
                        : RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(text)));
                updateResultCount();
            }
            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });
        refresh();
    }

    private JPanel buildTopArea() {
        JPanel area = new JPanel(new BorderLayout(0, 14));
        area.setOpaque(false);
        JPanel heading = new JPanel(new BorderLayout(18, 0));
        heading.setOpaque(false);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new javax.swing.BoxLayout(titles, javax.swing.BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Appointment schedule");
        title.setAlignmentX(LEFT_ALIGNMENT);
        title.setFont(new Font("Segoe UI", Font.BOLD, 23));
        title.setForeground(TEXT);
        JLabel subtitle = new JLabel("Book, reschedule, and review appointments by doctor and date.");
        subtitle.setAlignmentX(LEFT_ALIGNMENT);
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        subtitle.setForeground(MUTED);
        subtitle.setBorder(new EmptyBorder(4, 0, 0, 0));
        titles.add(title);
        titles.add(subtitle);
        JPanel searchBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        searchBox.setOpaque(false);
        JLabel searchLabel = new JLabel("Search");
        searchLabel.setForeground(MUTED);
        searchLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        search.setToolTipText("Search appointment, patient, doctor, status, or token");
        search.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        search.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),
                new EmptyBorder(7, 9, 7, 9)));
        searchBox.add(searchLabel);
        searchBox.add(search);
        searchBox.add(resultCount);
        resultCount.setForeground(MUTED);
        resultCount.setFont(new Font("Segoe UI", Font.BOLD, 12));
        heading.add(titles, BorderLayout.WEST);
        heading.add(searchBox, BorderLayout.EAST);
        area.add(heading, BorderLayout.NORTH);
        area.add(buildFilters(), BorderLayout.CENTER);
        return area;
    }

    private JPanel buildFilters() {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBackground(WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),
                new EmptyBorder(12, 14, 12, 14)));
        styleControl(patients);
        styleControl(doctors);
        styleControl(doctorFilter);
        styleControl(departments);
        styleControl(selectedDay);
        styleControl(weekly);
        selectedDay.setValue(java.util.Date.from(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()));
        selectedDay.setEditor(new JSpinner.DateEditor(selectedDay, "yyyy-MM-dd"));

        JPanel filters = new JPanel(new GridLayout(1, 5, 12, 8));
        filters.setOpaque(false);
        filters.add(control("Schedule / booking date", selectedDay));
        filters.add(control("Filter by doctor", doctorFilter));
        filters.add(control("Filter by department", departments));
        JPanel rangeBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        rangeBox.setOpaque(false);
        weekly.addActionListener(e -> refresh());
        rangeBox.add(weekly);
        filters.add(control("Date range", rangeBox));
        JButton refresh = actionButton("Refresh", false);
        refresh.addActionListener(e -> refresh());
        JPanel refreshBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
        refreshBox.setOpaque(false);
        refreshBox.add(refresh);
        filters.add(control("Update schedule", refreshBox));
        panel.add(filters, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildBookingForm() {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBackground(WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),
                new EmptyBorder(10, 14, 10, 14)));
        JPanel labels = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        labels.setOpaque(false);
        JLabel title = new JLabel("New appointment");
        title.setFont(new Font("Segoe UI", Font.BOLD, 15));
        title.setForeground(TEXT);
        JLabel note = new JLabel("Choose a patient and either a doctor or a department. Date is selected above.");
        note.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        note.setForeground(MUTED);
        labels.add(title);
        labels.add(note);
        JPanel form = new JPanel(new GridLayout(1, 5, 10, 0));
        form.setOpaque(false);
        styleControl(patients);
        styleControl(doctors);
        styleControl(bookingDepartment);
        styleControl(time);
        form.add(control("Patient", patients));
        form.add(control("Choose a doctor", doctors));
        form.add(control("Or choose department", bookingDepartment));
        form.add(control("Time (24-hour, HH:mm)", time));
        JButton book = actionButton("Book appointment", true);
        book.addActionListener(e -> Theme.safely(this, this::book));
        form.add(control("Confirm", book));
        panel.add(labels, BorderLayout.NORTH);
        panel.add(form, BorderLayout.CENTER);
        return panel;
    }
    private JPanel control(String label, java.awt.Component input) {
        JPanel box = new JPanel(new BorderLayout(0, 4));
        box.setOpaque(false);
        JLabel caption = new JLabel(label);
        caption.setFont(new Font("Segoe UI", Font.BOLD, 11));
        caption.setForeground(MUTED);
        box.add(caption, BorderLayout.NORTH);
        box.add(input, BorderLayout.CENTER);
        return box;
    }

    private JPanel buildActions() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 9));
        panel.setBackground(WHITE);
        panel.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, LINE));
        JButton undo = actionButton("Undo last change", true);
        JButton move = actionButton("Reschedule selected", false);
        JButton cancel = actionButton("Cancel selected", false);
        undo.addActionListener(e -> Theme.safely(this, this::undo));
        move.addActionListener(e -> Theme.safely(this, this::reschedule));
        cancel.addActionListener(e -> Theme.safely(this, this::cancel));
        JLabel hint = new JLabel("Undo reverses the latest successful appointment change.");
        hint.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        hint.setForeground(MUTED);
        panel.add(hint);
        panel.add(undo);
        panel.add(move);
        panel.add(cancel);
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

    private void styleControl(java.awt.Component component) {
        component.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        if (component instanceof JComboBox<?> combo) combo.setPreferredSize(new Dimension(150, 30));
        if (component instanceof JTextField field) {
            field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),
                    new EmptyBorder(5, 8, 5, 8)));
        }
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

    /** Reloads the patient, doctor and department lists without losing what the user had picked. */
    private void reloadPickersKeepingSelection() {
        Object patient = patients.getSelectedItem(), doctor = doctors.getSelectedItem();
        Object department = departments.getSelectedItem(), bookingDept = bookingDepartment.getSelectedItem();
        Object filter = doctorFilter.getSelectedItem();
        changingScheduleFilters = true;
        changingBookingSelection = true;
        try {
            loadPickers();
            patients.setSelectedItem(patient);
            doctors.setSelectedItem(doctor);
            departments.setSelectedItem(department);
            bookingDepartment.setSelectedItem(bookingDept);
            doctorFilter.setSelectedItem(filter);
        } finally {
            changingScheduleFilters = false;
            changingBookingSelection = false;
        }
        refresh();
    }

    private void loadPickers() {
        patients.removeAllItems();
        patients.addItem(new PatientChoice("", "Select a patient"));
        for (Patient p : clinic.activePatients())
            patients.addItem(new PatientChoice(p.getId(), p.getName()));
        doctors.removeAllItems();
        if (fixedDoctorId == null)
            doctors.addItem(new DoctorChoice("", "Select a doctor"));
        for (Doctor d : clinic.activeDoctors()) {
            if (fixedDoctorId == null || fixedDoctorId.equals(d.getId()))
                doctors.addItem(new DoctorChoice(d.getId(), d.getName()));
        }
        departments.removeAllItems();
        departments.addItem("All departments");
        for (String department : clinic.departments())
            departments.addItem(department);
        bookingDepartment.removeAllItems();
        bookingDepartment.addItem("Select a department");
        for (String department : clinic.departments())
            bookingDepartment.addItem(department);
        doctorFilter.removeAllItems();
        doctorFilter.addItem(new DoctorChoice("", "All doctors"));
        for (Doctor d : clinic.activeDoctors())
            doctorFilter.addItem(new DoctorChoice(d.getId(), d.getName()));
    }

    private String patientName(String id) {
        return clinic.activePatients().stream().filter(p -> p.getId().equals(id))
                .map(Patient::getName).findFirst().orElse(id);
    }

    private String doctorName(String id) {
        return clinic.activeDoctors().stream().filter(d -> d.getId().equals(id))
                .map(Doctor::getName).findFirst().orElse(id);
    }

    private void handleDoctorFilterChange() {
        if (changingScheduleFilters) return;
        DoctorChoice choice = (DoctorChoice) doctorFilter.getSelectedItem();
        if (choice != null && !choice.id().isBlank() && departments.getSelectedIndex() > 0) {
            changingScheduleFilters = true;
            departments.setSelectedIndex(0);
            changingScheduleFilters = false;
        }
        refresh();
    }

    private void handleDepartmentFilterChange() {
        if (changingScheduleFilters) return;
        String department = (String) departments.getSelectedItem();
        if (department != null && !department.equals("All departments") && doctorFilter.getSelectedIndex() > 0) {
            changingScheduleFilters = true;
            doctorFilter.setSelectedIndex(0);
            changingScheduleFilters = false;
        }
        refresh();
    }

    private void handleBookingDoctorChange() {
        if (changingBookingSelection) return;
        DoctorChoice choice = (DoctorChoice) doctors.getSelectedItem();
        if (choice != null && !choice.id().isBlank() && bookingDepartment.getSelectedIndex() > 0) {
            changingBookingSelection = true;
            bookingDepartment.setSelectedIndex(0);
            changingBookingSelection = false;
        }
        refresh();
    }

    private void handleBookingDepartmentChange() {
        if (changingBookingSelection) return;
        if (bookingDepartment.getSelectedIndex() > 0 && fixedDoctorId == null && doctors.getSelectedIndex() > 0) {
            changingBookingSelection = true;
            doctors.setSelectedIndex(0);
            changingBookingSelection = false;
        }
        refresh();
    }

    private List<Doctor> bookingDoctors() {
        List<Doctor> activeDoctors = clinic.activeDoctors();
        if (fixedDoctorId != null)
            return activeDoctors.stream().filter(d -> d.getId().equals(fixedDoctorId)).toList();

        DoctorChoice choice = (DoctorChoice) doctors.getSelectedItem();
        if (choice != null && !choice.id().isBlank())
            return activeDoctors.stream().filter(d -> d.getId().equals(choice.id())).toList();

        String department = (String) bookingDepartment.getSelectedItem();
        if (department != null && !department.equals("Select a department"))
            return activeDoctors.stream().filter(d -> d.getDepartment().equalsIgnoreCase(department)).toList();

        return activeDoctors;
    }
    private void book() {
        LocalDateTime dateTime = readStart();
        DoctorChoice doctor = (DoctorChoice) doctors.getSelectedItem();
        PatientChoice patient = (PatientChoice) patients.getSelectedItem();
        String department = (String) bookingDepartment.getSelectedItem();
        boolean doctorChosen = doctor != null && !doctor.id().isBlank();
        boolean departmentChosen = department != null && !department.equals("Select a department");

        if (!dateTime.isAfter(LocalDateTime.now())) {
            Theme.showResult(this, hospital.model.Result.fail(
                    "Choose a future date and time. The date selected above is used for this appointment."), "");
            return;
        }
        if (patient == null || patient.id().isBlank()) {
            Theme.showResult(this, hospital.model.Result.fail("Add or select an active patient first."), "");
            return;
        }
        if (doctorChosen && departmentChosen) {
            Theme.showResult(this, hospital.model.Result.fail("Choose either a doctor or a department."), "");
            return;
        }
        if (!doctorChosen && !departmentChosen) {
            Theme.showResult(this, hospital.model.Result.fail("Choose a doctor or a department."), "");
            return;
        }

        hospital.model.Result<Appointment> result = doctorChosen
                ? clinic.book(patient.id(), doctor.id(), dateTime)
                : clinic.bookInDepartment(patient.id(), department, dateTime);
        Theme.showResult(this, result, "Appointment booked.");
        if (result.isOk()) {
            weekly.setSelected(false);
            doctorFilter.setSelectedIndex(0);
            departments.setSelectedIndex(0);
            search.setText("");
            refresh();
        }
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

    private void undo() {
        if (!Theme.confirm(this, "Undo the most recent appointment change?"))
            return;
        hospital.model.Result<Void> result = clinic.undo();
        Theme.showResult(this, result, "The last appointment change was undone.");
        if (result.isOk())
            refresh();
    }

    private LocalDate selectedDate() {
        java.util.Date value = (java.util.Date) selectedDay.getValue();
        return value.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private LocalDateTime readStart() {
        try {
            selectedDay.commitEdit();
        } catch (java.text.ParseException exception) {
            throw new IllegalArgumentException("Enter the appointment date using yyyy-MM-dd.", exception);
        }
        LocalDate day = selectedDate();
        try {
            return LocalDateTime.of(day, LocalTime.parse(time.getText().trim()));
        } catch (java.time.format.DateTimeParseException exception) {
            throw new IllegalArgumentException("Enter the appointment time using 24-hour HH:mm format.", exception);
        }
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
        DoctorChoice choice = (DoctorChoice) doctorFilter.getSelectedItem();
        String doctorId = fixedDoctorId != null ? fixedDoctorId
                : choice == null || choice.id().isBlank() ? null : choice.id();
        LocalDate day = selectedDate();
        int dayCount = weekly.isSelected() ? 7 : 1;
        List<Appointment> rows = clinic.schedule(doctorId, day, day.plusDays(dayCount - 1L));
        String department = (String) departments.getSelectedItem();
        if (department != null && !department.equals("All departments")) {
            List<String> departmentDoctorIds = clinic.activeDoctors().stream()
                    .filter(d -> d.getDepartment().equalsIgnoreCase(department))
                    .map(Doctor::getId).toList();
            rows = rows.stream().filter(a -> departmentDoctorIds.contains(a.getDoctorId())).toList();
        }
        tableModel.setRows(rows);
        updateResultCount();
        weekGrid.refresh(day, dayCount, bookingDoctors());
    }

    private void updateResultCount() {
        int count = sorter.getViewRowCount();
        resultCount.setText(count + (count == 1 ? " appointment" : " appointments"));
    }

    static final class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        public java.awt.Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focus, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, focus, row, column);
            setOpaque(true);
            String status = String.valueOf(value);
            java.awt.Color color = status.equals("CANCELLED") || status.equals("NO_SHOW")
                    ? new Color(177, 80, 69)
                    : status.equals("CHECKED_IN") || status.equals("COMPLETED")
                            ? new Color(74, 137, 85) : new Color(186, 139, 56);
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
