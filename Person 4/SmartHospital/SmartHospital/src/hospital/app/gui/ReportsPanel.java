package hospital.app.gui;

import hospital.app.ReportService;
import hospital.ui.ListTableModel;
import hospital.ui.Theme;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.*;

/** Pick a date range, see revenue per day and appointments per doctor, export to CSV. */
public class ReportsPanel extends JPanel {
    private final ReportService reports;
    private final JTextField from = new JTextField(LocalDate.now().minusDays(6).toString(), 9);
    private final JTextField to = new JTextField(LocalDate.now().toString(), 9);
    private final ListTableModel<Map.Entry<LocalDate, Double>> revenue = new ListTableModel<>(
            new String[]{"Date", "Revenue (EGP)"}, e -> new Object[]{e.getKey(), String.format("%,.2f", e.getValue())});
    private final ListTableModel<Map.Entry<String, Integer>> doctors = new ListTableModel<>(
            new String[]{"Doctor", "Appointments"}, e -> new Object[]{e.getKey(), e.getValue()});

    public ReportsPanel(ReportService reports) {
        this.reports = reports;
        setLayout(new BorderLayout(Theme.GAP, Theme.GAP));
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(Theme.GAP, Theme.GAP, Theme.GAP, Theme.GAP));

        from.getAccessibleContext().setAccessibleName("From date");
        to.getAccessibleContext().setAccessibleName("To date");
        JButton show = Theme.primaryButton("Show");
        JButton export = Theme.primaryButton("Export CSV");
        show.addActionListener(e -> Theme.safely(this, this::refresh));
        export.addActionListener(e -> Theme.safely(this, this::exportCsv));

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.GAP, 0));
        bar.setOpaque(false);
        bar.add(new JLabel("From (yyyy-mm-dd)"));
        bar.add(from);
        bar.add(new JLabel("To"));
        bar.add(to);
        bar.add(show);
        bar.add(export);

        JPanel tables = new JPanel(new GridLayout(1, 2, Theme.GAP, 0));
        tables.setOpaque(false);
        tables.add(Theme.card("Revenue per day", new JScrollPane(new JTable(revenue))));
        tables.add(Theme.card("Appointments per doctor", new JScrollPane(new JTable(doctors))));

        add(bar, BorderLayout.NORTH);
        add(tables, BorderLayout.CENTER);
        refresh();
    }

    private void refresh() {
        LocalDate[] range = readRange();
        if (range == null) return;
        revenue.setRows(new ArrayList<>(reports.revenuePerDay(range[0], range[1]).entrySet()));
        doctors.setRows(new ArrayList<>(reports.appointmentsPerDoctor(range[0], range[1]).entrySet()));
    }

    private void exportCsv() {
        LocalDate[] range = readRange();
        if (range == null) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new java.io.File("report.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        List<String> lines = new ArrayList<>();
        lines.add("Date,Revenue");
        reports.revenuePerDay(range[0], range[1]).forEach((d, r) -> lines.add(d + "," + r));
        lines.add("");
        lines.add("Doctor,Appointments");
        reports.appointmentsPerDoctor(range[0], range[1]).forEach((d, n) -> lines.add("\"" + d + "\"," + n));
        try {
            Files.write(Path.of(chooser.getSelectedFile().getPath()), lines);
            JOptionPane.showMessageDialog(this, "Saved " + chooser.getSelectedFile().getName());
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Could not write the file: " + e.getMessage(),
                    "Export failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Returns {from, to}, or null after telling the user what is wrong. */
    private LocalDate[] readRange() {
        try {
            LocalDate a = LocalDate.parse(from.getText().trim()), b = LocalDate.parse(to.getText().trim());
            if (b.isBefore(a)) { warn("The end date is before the start date."); return null; }
            if (a.plusDays(366).isBefore(b)) { warn("Please choose a range of at most one year."); return null; }
            return new LocalDate[]{a, b};
        } catch (DateTimeParseException e) {
            warn("Dates must look like 2026-12-20.");
            return null;
        }
    }

    private void warn(String text) {
        JOptionPane.showMessageDialog(this, text, "Check the dates", JOptionPane.WARNING_MESSAGE);
    }
}
