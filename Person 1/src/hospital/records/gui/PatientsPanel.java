package hospital.records.gui;

import hospital.model.*;
import hospital.records.RecordsService;
import hospital.ui.ListTableModel;
import hospital.ui.Theme;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Patient directory: search, filter, sort, add, edit, activate, patient file. */
public class PatientsPanel extends JPanel {

    private final RecordsService records;
    private final JTextField search = new JTextField(20);
    private final JCheckBox activeOnly = new JCheckBox("Active only", true);
    private final ListTableModel<Patient> model = new ListTableModel<>(
            new String[]{"ID", "Name", "Phone", "Address", "Date of birth", "Emergency contact", "Active"},
            p -> new Object[]{p.getId(), p.getName(), p.getPhone(), p.getAddress(),
                    p.getDateOfBirth(), p.getEmergencyContact(), p.isActive() ? "Yes" : "No"});
    private final JTable table = new JTable(model);

    public PatientsPanel(RecordsService records) {
        this.records = records;
        setLayout(new BorderLayout(Theme.GAP, Theme.GAP));
        setBorder(BorderFactory.createEmptyBorder(Theme.GAP, Theme.GAP, Theme.GAP, Theme.GAP));

        table.setRowSorter(new TableRowSorter<>(model));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JButton add = Theme.primaryButton("Add patient");
        JButton edit = Theme.primaryButton("Edit");
        JButton toggle = Theme.primaryButton("Activate / Deactivate");
        JButton file = Theme.primaryButton("Patient file");

        add.addActionListener(e -> Theme.safely(this, () -> form(null)));
        edit.addActionListener(e -> Theme.safely(this, () -> {
            Patient p = selected();
            if (p != null) form(p);
        }));
        toggle.addActionListener(e -> Theme.safely(this, this::toggleActive));
        file.addActionListener(e -> Theme.safely(this, this::showFile));
        activeOnly.addActionListener(e -> refresh());
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { refresh(); }
            public void removeUpdate(DocumentEvent e) { refresh(); }
            public void changedUpdate(DocumentEvent e) { refresh(); }
        });

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.GAP, Theme.GAP));
        top.add(new JLabel("Search (ID, name, phone):"));
        top.add(search);
        top.add(activeOnly);
        top.add(add);
        top.add(edit);
        top.add(toggle);
        top.add(file);

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        refresh();
    }

    public void refresh() {
        model.setRows(records.searchPatients(search.getText(), activeOnly.isSelected()));
    }

    private Patient selected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            Theme.showResult(this, Result.fail("Select a patient first."), "");
            return null;
        }
        return model.rowAt(table.convertRowIndexToModel(row));
    }

    private void form(Patient existing) {
        JTextField name = new JTextField(existing == null ? "" : existing.getName(), 20);
        JTextField phone = new JTextField(existing == null ? "" : existing.getPhone(), 20);
        JTextField address = new JTextField(existing == null ? "" : existing.getAddress(), 20);
        JTextField dob = new JTextField(existing == null ? "" : existing.getDateOfBirth().toString(), 20);
        JTextField emergency = new JTextField(existing == null ? "" : existing.getEmergencyContact(), 20);

        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel("Name *"));
        form.add(name);
        form.add(new JLabel("Phone * (01XXXXXXXXX)"));
        form.add(phone);
        form.add(new JLabel("Address"));
        form.add(address);
        form.add(new JLabel("Date of birth * (yyyy-MM-dd)"));
        form.add(dob);
        form.add(new JLabel("Emergency contact"));
        form.add(emergency);

        while (true) {
            int answer = JOptionPane.showConfirmDialog(this, form,
                    existing == null ? "Add patient" : "Edit patient",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) return;

            LocalDate birth;
            try {
                birth = LocalDate.parse(dob.getText().trim());
            } catch (DateTimeParseException ex) {
                Theme.showResult(this, Result.fail("Date of birth must look like 2000-01-31."), "");
                continue;
            }
            Result<?> r = existing == null
                    ? records.addPatient(name.getText(), phone.getText(), address.getText(), birth, emergency.getText())
                    : records.updatePatient(existing.getId(), name.getText(), phone.getText(),
                            address.getText(), birth, emergency.getText());
            Theme.showResult(this, r, existing == null ? "Patient registered." : "Patient updated.");
            if (r.isOk()) break;   // on error the dialog opens again with the same text
        }
        refresh();
    }

    private void toggleActive() {
        Patient p = selected();
        if (p == null) return;
        if (p.isActive() && !Theme.confirm(this, "Deactivate " + p.getName() + "? History is kept.")) return;
        Result<Void> r = records.setPatientActive(p.getId(), !p.isActive());
        Theme.showResult(this, r, "Patient status changed.");
        refresh();
    }

    private void showFile() {
        Patient p = selected();
        if (p == null) return;

        Map<String, String> doctorNames = new HashMap<>();
        for (Doctor d : records.doctors(false)) doctorNames.put(d.getId(), d.getName());

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Appointments", tablePane(
                new String[]{"ID", "Doctor", "Start", "Status"},
                records.appointmentsOf(p.getId()),
                a -> new Object[]{a.getId(), doctorNames.getOrDefault(a.getDoctorId(), a.getDoctorId()),
                        a.getStart(), a.getStatus()}));
        tabs.addTab("Visits", tablePane(
                new String[]{"ID", "Date", "Doctor", "Diagnosis"},
                records.visitsOf(p.getId()),
                c -> new Object[]{c.getId(), c.getTime(),
                        doctorNames.getOrDefault(c.getDoctorId(), c.getDoctorId()), c.getDiagnosis()}));
        tabs.addTab("Invoices", tablePane(
                new String[]{"ID", "Total", "Paid", "Balance", "Status"},
                records.invoicesOf(p.getId()),
                i -> new Object[]{i.getId(), String.format("%.2f", i.total()),
                        String.format("%.2f", i.paid()), String.format("%.2f", i.balance()), i.getStatus()}));
        tabs.setPreferredSize(new Dimension(650, 320));

        JOptionPane.showMessageDialog(this, tabs,
                "Patient file: " + p.getName() + " (" + p.getId() + ")", JOptionPane.PLAIN_MESSAGE);
    }

    private static <T> JScrollPane tablePane(String[] columns, List<T> rows, Function<T, Object[]> toRow) {
        ListTableModel<T> m = new ListTableModel<>(columns, toRow);
        m.setRows(rows);
        JTable t = new JTable(m);
        t.setRowSorter(new TableRowSorter<>(m));
        return new JScrollPane(t);
    }
}