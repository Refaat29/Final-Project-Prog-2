package hospital.billing.gui;

import hospital.billing.PharmacyService;
import hospital.model.Medication;
import hospital.model.Patient;
import hospital.model.Prescription;
import hospital.model.Result;
import hospital.ui.ListTableModel;
import hospital.ui.Theme;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.TableRowSorter;

/** Pending prescriptions: check availability, dispense fully or partly, or reject. */
public class DispensePanel extends JPanel {
    private final PharmacyService pharmacy;
    private final ListTableModel<Prescription> model;
    private final JTable table;
    private final JLabel summary = new JLabel();
    private final JSpinner amount = new JSpinner(new SpinnerNumberModel(1, 1, 10_000, 1));

    public DispensePanel(PharmacyService pharmacy) {
        this.pharmacy = pharmacy;
        model = new ListTableModel<>(
                new String[] {"ID", "Patient", "Medication", "Dosage", "Frequency", "Duration",
                        "Prescribed", "Dispensed", "Remaining", "In stock", "Status"},
                p -> new Object[] {p.getId(), patientName(p.getPatientId()), medicationName(p.getMedicationId()),
                        p.getDosage(), p.getFrequency(), p.getDuration(), p.getQuantity(), p.getDispensed(),
                        p.remaining(), stockOf(p.getMedicationId()), p.getStatus()});
        table = new JTable(model);
        table.setRowSorter(new TableRowSorter<>(model));
        table.setRowHeight(24);

        setLayout(new BorderLayout(Theme.GAP, Theme.GAP));
        setBorder(BorderFactory.createEmptyBorder(Theme.GAP, Theme.GAP, Theme.GAP, Theme.GAP));
        setBackground(Theme.BACKGROUND);
        summary.setFont(Theme.BODY);
        add(summary, BorderLayout.NORTH);
        add(Theme.card("Pending prescriptions", new JScrollPane(table)), BorderLayout.CENTER);

        JButton dispense = Theme.primaryButton("Dispense");
        JButton reject = new JButton("Reject");
        JButton reload = new JButton("Refresh");
        dispense.addActionListener(e -> Theme.safely(this, this::dispense));
        reject.addActionListener(e -> Theme.safely(this, this::reject));
        reload.addActionListener(e -> refresh());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.GAP, 0));
        actions.setOpaque(false);
        actions.add(new JLabel("Amount")); actions.add(amount);
        actions.add(dispense); actions.add(reject); actions.add(reload);
        add(Theme.card("Dispense selected", actions), BorderLayout.SOUTH);
        refresh();
    }

    private void dispense() {
        Prescription p = selected();
        if (p == null) { Theme.showResult(this, Result.fail("Select a prescription first."), ""); return; }
        Theme.showResult(this, pharmacy.dispense(p.getId(), (Integer) amount.getValue()), "Medication dispensed.");
        refresh();
    }

    private void reject() {
        Prescription p = selected();
        if (p == null) { Theme.showResult(this, Result.fail("Select a prescription first."), ""); return; }
        String reason = JOptionPane.showInputDialog(this, "Why is " + p.getId() + " being rejected?",
                "Reject prescription", JOptionPane.QUESTION_MESSAGE);
        if (reason == null) return;
        if (!Theme.confirm(this, "Reject prescription " + p.getId() + "? This can't be undone.")) return;
        Theme.showResult(this, pharmacy.reject(p.getId(), reason), "Prescription rejected.");
        refresh();
    }

    private Prescription selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.rowAt(table.convertRowIndexToModel(row));
    }

    private String patientName(String id) {
        Patient p = pharmacy.patient(id);
        return p == null ? id : p.getName();
    }

    private String medicationName(String id) {
        Medication m = pharmacy.medication(id);
        return m == null ? id + " (missing)" : m.getName();
    }

    private Object stockOf(String id) {
        Medication m = pharmacy.medication(id);
        return m == null ? "-" : m.getQuantity();
    }

    /** Reloads the table from the service. */
    public void refresh() {
        model.setRows(pharmacy.pending());
        summary.setText(model.getRowCount() == 0 ? "No prescriptions are waiting."
                : model.getRowCount() + " prescriptions waiting");
        summary.setForeground(Theme.MUTED);
    }
}
