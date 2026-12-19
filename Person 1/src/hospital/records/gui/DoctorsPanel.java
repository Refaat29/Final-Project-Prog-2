package hospital.records.gui;

import hospital.model.*;
import hospital.records.RecordsService;
import hospital.ui.ListTableModel;
import hospital.ui.Theme;

import javax.swing.*;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/** Doctors table with department filter, add/edit form and departments. */
public class DoctorsPanel extends JPanel {

    private static final String ALL = "All departments";

    private final RecordsService records;
    private final JComboBox<String> filter = new JComboBox<>();
    private boolean loading = false;
    private final ListTableModel<Doctor> model = new ListTableModel<>(
            new String[]{"ID", "Name", "Department", "Specialty", "Hours", "Slot (min)", "Fee", "Active"},
            d -> new Object[]{d.getId(), d.getName(), d.getDepartment(), d.getSpecialty(),
                    d.getStartTime() + " - " + d.getEndTime(), d.getSlotMinutes(),
                    String.format("%.2f", d.getFee()), d.isActive() ? "Yes" : "No"});
    private final JTable table = new JTable(model);

    public DoctorsPanel(RecordsService records) {
        this.records = records;
        setLayout(new BorderLayout(Theme.GAP, Theme.GAP));
        setBorder(BorderFactory.createEmptyBorder(Theme.GAP, Theme.GAP, Theme.GAP, Theme.GAP));

        table.setRowSorter(new TableRowSorter<>(model));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JButton add = Theme.primaryButton("Add doctor");
        JButton edit = Theme.primaryButton("Edit");
        JButton toggle = Theme.primaryButton("Activate / Deactivate");
        JButton dept = Theme.primaryButton("Add department");

        add.addActionListener(e -> Theme.safely(this, () -> form(null)));
        edit.addActionListener(e -> Theme.safely(this, () -> {
            Doctor d = selected();
            if (d != null) form(d);
        }));
        toggle.addActionListener(e -> Theme.safely(this, this::toggleActive));
        dept.addActionListener(e -> Theme.safely(this, this::addDepartment));
        filter.addActionListener(e -> { if (!loading) refresh(); });

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.GAP, Theme.GAP));
        top.add(new JLabel("Department:"));
        top.add(filter);
        top.add(add);
        top.add(edit);
        top.add(toggle);
        top.add(dept);

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        reloadDepartments();
        refresh();
    }

    private void reloadDepartments() {
        loading = true;
        Object keep = filter.getSelectedItem();
        filter.removeAllItems();
        filter.addItem(ALL);
        for (String d : records.departments()) filter.addItem(d);
        if (keep != null) filter.setSelectedItem(keep);
        loading = false;
    }

    public void refresh() {
        String dep = (String) filter.getSelectedItem();
        List<Doctor> rows = (dep == null || dep.equals(ALL))
                ? records.doctors(false) : records.doctorsIn(dep);
        model.setRows(rows);
    }

    private Doctor selected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            Theme.showResult(this, Result.fail("Select a doctor first."), "");
            return null;
        }
        return model.rowAt(table.convertRowIndexToModel(row));
    }

    private void form(Doctor existing) {
        List<String> deps = records.departments();
        if (deps.isEmpty()) {
            Theme.showResult(this, Result.fail("Add a department first."), "");
            return;
        }
        JTextField name = new JTextField(existing == null ? "" : existing.getName(), 20);
        JComboBox<String> department = new JComboBox<>(deps.toArray(new String[0]));
        if (existing != null) department.setSelectedItem(existing.getDepartment());
        JTextField specialty = new JTextField(existing == null ? "" : existing.getSpecialty(), 20);
        JTextField start = new JTextField(existing == null ? "09:00" : existing.getStartTime().toString(), 20);
        JTextField end = new JTextField(existing == null ? "17:00" : existing.getEndTime().toString(), 20);
        JTextField slot = new JTextField(existing == null ? "30" : String.valueOf(existing.getSlotMinutes()), 20);
        JTextField fee = new JTextField(existing == null ? "" : String.valueOf(existing.getFee()), 20);

        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel("Name *"));
        form.add(name);
        form.add(new JLabel("Department *"));
        form.add(department);
        form.add(new JLabel("Specialty *"));
        form.add(specialty);
        form.add(new JLabel("Start time (HH:mm)"));
        form.add(start);
        form.add(new JLabel("End time (HH:mm)"));
        form.add(end);
        form.add(new JLabel("Slot length (10-60 min)"));
        form.add(slot);
        form.add(new JLabel("Fee"));
        form.add(fee);

        while (true) {
            int answer = JOptionPane.showConfirmDialog(this, form,
                    existing == null ? "Add doctor" : "Edit doctor",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) return;

            LocalTime s, e;
            int slotMinutes;
            double feeValue;
            try {
                s = LocalTime.parse(start.getText().trim());
                e = LocalTime.parse(end.getText().trim());
            } catch (DateTimeParseException ex) {
                Theme.showResult(this, Result.fail("Times must look like 09:00 (two digits for the hour)."), "");
                continue;
            }
            try {
                slotMinutes = Integer.parseInt(slot.getText().trim());
            } catch (NumberFormatException ex) {
                Theme.showResult(this, Result.fail("Slot length must be a whole number."), "");
                continue;
            }
            try {
                feeValue = Double.parseDouble(fee.getText().trim());
            } catch (NumberFormatException ex) {
                Theme.showResult(this, Result.fail("Fee must be a number."), "");
                continue;
            }
            String dep = (String) department.getSelectedItem();
            Result<?> r = existing == null
                    ? records.addDoctor(name.getText(), dep, specialty.getText(), s, e, slotMinutes, feeValue)
                    : records.updateDoctor(existing.getId(), name.getText(), dep, specialty.getText(),
                            s, e, slotMinutes, feeValue);
            Theme.showResult(this, r, existing == null ? "Doctor added." : "Doctor updated.");
            if (r.isOk()) break;
        }
        refresh();
    }

    private void toggleActive() {
        Doctor d = selected();
        if (d == null) return;
        if (d.isActive() && !Theme.confirm(this, "Deactivate " + d.getName() + "? They can no longer be booked."))
            return;
        Result<Void> r = records.setDoctorActive(d.getId(), !d.isActive());
        Theme.showResult(this, r, "Doctor status changed.");
        refresh();
    }

    private void addDepartment() {
        String name = JOptionPane.showInputDialog(this, "New department name:");
        if (name == null) return;
        Result<Void> r = records.addDepartment(name);
        Theme.showResult(this, r, "Department added.");
        reloadDepartments();
    }
}