package hospital.records.gui;

import hospital.model.*;
import hospital.records.ConsultationService;
import hospital.ui.ListTableModel;
import hospital.ui.Theme;

import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;

/**
 * Doctor's screen. Flow: load the patient being seen, fill the form, add prescriptions
 * to a local list, press "Complete visit" (creates the consultation, then the prescriptions).
 */
public class ConsultationPanel extends JPanel {

    private record Rx(Medication med, String dosage, String frequency, String duration,
                      String instructions, int quantity) {}

    private final ConsultationService consult;
    private final User doctor;

    private Appointment current;
    private List<Medication> meds = new ArrayList<>();
    private final List<Rx> rxList = new ArrayList<>();

    private final JLabel summary = new JLabel("No patient loaded.");
    private final JTextArea symptoms = new JTextArea(3, 25);
    private final JTextArea vitals = new JTextArea(3, 25);
    private final JTextArea diagnosis = new JTextArea(3, 25);
    private final JTextArea notes = new JTextArea(3, 25);
    private final JTextArea tests = new JTextArea(3, 25);

    private final JComboBox<String> medBox = new JComboBox<>();
    private final JTextField dosage = new JTextField(12);
    private final JTextField frequency = new JTextField(12);
    private final JTextField duration = new JTextField(12);
    private final JTextField instructions = new JTextField(12);
    private final JSpinner quantity = new JSpinner(new SpinnerNumberModel(1, 1, 100, 1));

    private final ListTableModel<Consultation> historyModel = new ListTableModel<>(
            new String[]{"Date", "Diagnosis"},
            c -> new Object[]{c.getTime().toLocalDate(), c.getDiagnosis()});
    private final ListTableModel<Rx> rxModel = new ListTableModel<>(
            new String[]{"Medicine", "Dosage", "Frequency", "Duration", "Qty"},
            r -> new Object[]{r.med().getName(), r.dosage(), r.frequency(), r.duration(), r.quantity()});
    private final JTable rxTable = new JTable(rxModel);
    private final JButton complete = Theme.primaryButton("Complete visit");

    public ConsultationPanel(ConsultationService consult, User doctor) {
        this.consult = consult;
        this.doctor = doctor;
        setLayout(new BorderLayout(Theme.GAP, Theme.GAP));
        setBorder(BorderFactory.createEmptyBorder(Theme.GAP, Theme.GAP, Theme.GAP, Theme.GAP));

        // top: current patient
        JButton load = Theme.primaryButton("Load current patient");
        load.addActionListener(e -> Theme.safely(this, this::loadCurrent));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.GAP, Theme.GAP));
        top.add(load);
        top.add(summary);
        add(top, BorderLayout.NORTH);

        // west: history
        JTable historyTable = new JTable(historyModel);
        JScrollPane historyPane = new JScrollPane(historyTable);
        historyPane.setPreferredSize(new Dimension(280, 100));
        add(Theme.card("Patient history", historyPane), BorderLayout.WEST);

        // center: visit form (left) + prescriptions (right)
        JPanel visit = new JPanel(new GridLayout(0, 1, 4, 4));
        visit.add(labeled("Symptoms *", symptoms));
        visit.add(labeled("Vitals", vitals));
        visit.add(labeled("Diagnosis *", diagnosis));
        visit.add(labeled("Notes", notes));
        visit.add(labeled("Tests requested", tests));

        JButton addRx = Theme.primaryButton("Add prescription");
        JButton removeRx = Theme.primaryButton("Remove selected");
        addRx.addActionListener(e -> Theme.safely(this, this::addPrescription));
        removeRx.addActionListener(e -> Theme.safely(this, this::removePrescription));

        JPanel rxForm = new JPanel(new GridLayout(0, 2, 4, 4));
        rxForm.add(new JLabel("Medicine"));
        rxForm.add(medBox);
        rxForm.add(new JLabel("Dosage *"));
        rxForm.add(dosage);
        rxForm.add(new JLabel("Frequency *"));
        rxForm.add(frequency);
        rxForm.add(new JLabel("Duration"));
        rxForm.add(duration);
        rxForm.add(new JLabel("Instructions"));
        rxForm.add(instructions);
        rxForm.add(new JLabel("Quantity (1-100)"));
        rxForm.add(quantity);
        rxForm.add(addRx);
        rxForm.add(removeRx);

        JPanel rxPanel = new JPanel(new BorderLayout(4, 4));
        rxPanel.add(rxForm, BorderLayout.NORTH);
        rxPanel.add(new JScrollPane(rxTable), BorderLayout.CENTER);

        JPanel center = new JPanel(new GridLayout(1, 2, Theme.GAP, Theme.GAP));
        center.add(Theme.card("Visit", visit));
        center.add(Theme.card("Prescriptions", rxPanel));
        add(center, BorderLayout.CENTER);

        // south: complete
        complete.addActionListener(e -> Theme.safely(this, this::completeVisit));
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(complete);
        add(bottom, BorderLayout.SOUTH);

        loadCurrent();
    }

    private static JPanel labeled(String text, JTextArea area) {
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        JPanel p = new JPanel(new BorderLayout());
        p.add(new JLabel(text), BorderLayout.NORTH);
        p.add(new JScrollPane(area), BorderLayout.CENTER);
        return p;
    }

    public void loadCurrent() {
        current = consult.inProgressOf(doctor.getDoctorId());
        meds = consult.medications();
        medBox.removeAllItems();
        for (Medication m : meds) medBox.addItem(m.getName() + " (stock " + m.getQuantity() + ")");

        if (current == null) {
            summary.setText("No patient in progress. Use \"Call next\" in the Queue screen.");
            historyModel.setRows(new ArrayList<>());
            complete.setEnabled(false);
            return;
        }
        Patient p = consult.patient(current.getPatientId());
        if (p != null) {
            int age = Period.between(p.getDateOfBirth(), LocalDate.now()).getYears();
            summary.setText(p.getName() + "  |  " + p.getId() + "  |  age " + age + "  |  " + p.getPhone());
        }
        historyModel.setRows(consult.history(current.getPatientId()));
        complete.setEnabled(true);
    }

    private void addPrescription() {
        int index = medBox.getSelectedIndex();
        if (index < 0) {
            Theme.showResult(this, Result.fail("Choose a medicine."), "");
            return;
        }
        if (dosage.getText().trim().isEmpty() || frequency.getText().trim().isEmpty()) {
            Theme.showResult(this, Result.fail("Dosage and frequency are required."), "");
            return;
        }
        rxList.add(new Rx(meds.get(index), dosage.getText().trim(), frequency.getText().trim(),
                duration.getText().trim(), instructions.getText().trim(), (Integer) quantity.getValue()));
        rxModel.setRows(new ArrayList<>(rxList));
        dosage.setText("");
        frequency.setText("");
        duration.setText("");
        instructions.setText("");
        quantity.setValue(1);
    }

    private void removePrescription() {
        int row = rxTable.getSelectedRow();
        if (row < 0) {
            Theme.showResult(this, Result.fail("Select a prescription first."), "");
            return;
        }
        rxList.remove(row);
        rxModel.setRows(new ArrayList<>(rxList));
    }

    private void completeVisit() {
        if (current == null) {
            Theme.showResult(this, Result.fail("There is no patient in progress."), "");
            return;
        }
        if (!Theme.confirm(this, "Complete this visit? It cannot be changed afterwards.")) return;

        Result<Consultation> r = consult.complete(current.getId(), symptoms.getText(), vitals.getText(),
                diagnosis.getText(), notes.getText(), tests.getText());
        if (!r.isOk()) {
            Theme.showResult(this, r, "");
            return;
        }
        StringBuilder errors = new StringBuilder();
        for (Rx x : rxList) {
            Result<Prescription> pr = consult.prescribe(r.value().getId(), x.med().getId(), x.dosage(),
                    x.frequency(), x.duration(), x.instructions(), x.quantity());
            if (!pr.isOk()) errors.append("- ").append(x.med().getName()).append(": ").append(pr.error()).append("\n");
        }
        if (errors.length() == 0) {
            Theme.showResult(this, r, "Visit completed with " + rxList.size() + " prescription(s).");
        } else {
            Theme.showResult(this, Result.fail("Visit saved, but these prescriptions failed:\n" + errors), "");
        }
        clearForm();
        loadCurrent();
    }

    private void clearForm() {
        symptoms.setText("");
        vitals.setText("");
        diagnosis.setText("");
        notes.setText("");
        tests.setText("");
        rxList.clear();
        rxModel.setRows(new ArrayList<>());
    }
}