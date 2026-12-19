package hospital.billing.gui;

import hospital.billing.PharmacyService;
import hospital.model.Medication;
import hospital.ui.ListTableModel;
import hospital.ui.Theme;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

/** Pharmacy inventory: stock levels, reorder thresholds, low-stock badges, add stock. */
public class InventoryPanel extends JPanel {
    private final PharmacyService pharmacy;
    private final ListTableModel<Medication> model = new ListTableModel<>(
            new String[] {"ID", "Medication", "In stock", "Reorder level", "Unit price", "Status"},
            m -> new Object[] {m.getId(), m.getName(), m.getQuantity(), m.getReorderLevel(),
                    String.format("%.2f", m.getUnitPrice()), m.isLowStock() ? "Low stock" : "OK"});
    private final JTable table = new JTable(model);
    private final JLabel summary = new JLabel();

    private final JTextField name = new JTextField(14);
    private final JSpinner quantity = new JSpinner(new SpinnerNumberModel(0, 0, 1_000_000, 1));
    private final JSpinner reorder = new JSpinner(new SpinnerNumberModel(10, 0, 1_000_000, 1));
    private final JSpinner price = new JSpinner(new SpinnerNumberModel(1.0, 0.0, 1_000_000.0, 0.5));
    private final JSpinner restockAmount = new JSpinner(new SpinnerNumberModel(10, 1, 1_000_000, 1));

    public InventoryPanel(PharmacyService pharmacy) {
        this.pharmacy = pharmacy;
        setLayout(new BorderLayout(Theme.GAP, Theme.GAP));
        setBorder(BorderFactory.createEmptyBorder(Theme.GAP, Theme.GAP, Theme.GAP, Theme.GAP));
        setBackground(Theme.BACKGROUND);

        table.setRowSorter(new TableRowSorter<>(model));
        table.setRowHeight(24);
        table.getColumnModel().getColumn(5).setCellRenderer(new StatusRenderer());
        summary.setFont(Theme.BODY);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(summary, BorderLayout.WEST);
        add(top, BorderLayout.NORTH);
        add(Theme.card("Medication inventory", new JScrollPane(table)), BorderLayout.CENTER);
        add(buildForms(), BorderLayout.SOUTH);
        refresh();
    }

    private JPanel buildForms() {
        JButton add = Theme.primaryButton("Add medication");
        add.addActionListener(e -> Theme.safely(this, this::addMedication));
        JPanel addRow = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.GAP, 0));
        addRow.setOpaque(false);
        addRow.add(new JLabel("Name")); addRow.add(name);
        addRow.add(new JLabel("Quantity")); addRow.add(quantity);
        addRow.add(new JLabel("Reorder at")); addRow.add(reorder);
        addRow.add(new JLabel("Unit price")); addRow.add(price);
        addRow.add(add);

        JButton restock = Theme.primaryButton("Add stock to selected");
        restock.addActionListener(e -> Theme.safely(this, this::restock));
        JPanel restockRow = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.GAP, 0));
        restockRow.setOpaque(false);
        restockRow.add(new JLabel("Amount")); restockRow.add(restockAmount);
        restockRow.add(restock);

        JPanel both = new JPanel(new BorderLayout(0, Theme.GAP));
        both.setOpaque(false);
        both.add(addRow, BorderLayout.NORTH);
        both.add(restockRow, BorderLayout.SOUTH);
        return Theme.card("Stock actions", both);
    }

    private void addMedication() {
        var r = pharmacy.addMedication(name.getText(), (Integer) quantity.getValue(),
                (Integer) reorder.getValue(), ((Number) price.getValue()).doubleValue());
        Theme.showResult(this, r, "Medication added.");
        if (r.isOk()) { name.setText(""); refresh(); }
    }

    private void restock() {
        Medication m = selected();
        if (m == null) { Theme.showResult(this, hospital.model.Result.fail("Select a medication first."), ""); return; }
        var r = pharmacy.restock(m.getId(), (Integer) restockAmount.getValue());
        Theme.showResult(this, r, "Stock updated.");
        refresh();
    }

    private Medication selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.rowAt(table.convertRowIndexToModel(row));
    }

    /** Reloads the table from the service. */
    public void refresh() {
        model.setRows(pharmacy.medications());
        int low = pharmacy.lowStock().size();
        summary.setText(model.getRowCount() == 0
                ? "No medications yet. Add the first one below."
                : model.getRowCount() + " medications, " + low + " low on stock");
        summary.setForeground(low > 0 ? Theme.DANGER : Theme.MUTED);
    }

    /** Shows the Status column as a coloured pill. */
    private static class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean sel, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, value, sel, focus, row, col);
            boolean low = "Low stock".equals(value);
            setHorizontalAlignment(CENTER);
            setForeground(Color.WHITE);
            setBackground(low ? Theme.DANGER : Theme.SUCCESS);
            return this;
        }
    }
}
