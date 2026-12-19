package hospital.billing.gui;

import hospital.billing.BillingService;
import hospital.model.Consultation;
import hospital.model.Invoice;
import hospital.model.InvoiceItem;
import hospital.model.InvoiceStatus;
import hospital.model.Patient;
import hospital.model.Payment;
import hospital.model.Result;
import hospital.ui.ListTableModel;
import hospital.ui.Theme;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.TableRowSorter;

/** Billing: invoice uninvoiced visits, show items and totals, record full or partial payments. */
public class BillingPanel extends JPanel {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final BillingService billing;
    private final String receivedBy;

    private final ListTableModel<Consultation> visits;
    private final JTable visitTable;
    private final List<InvoiceItem> extras = new ArrayList<>();
    private final ListTableModel<InvoiceItem> extraModel = new ListTableModel<>(
            new String[] {"Extra service", "Qty", "Price"},
            i -> new Object[] {i.getDescription(), i.getQuantity(), money(i.getUnitPrice())});
    private final JTextField serviceName = new JTextField(10);
    private final JSpinner serviceQty = new JSpinner(new SpinnerNumberModel(1, 1, 1000, 1));
    private final JSpinner servicePrice = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 1_000_000.0, 10.0));
    private final JSpinner discount = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 100.0, 5.0));
    private final JTextField discountReason = new JTextField(12);

    private final JComboBox<String> filter = new JComboBox<>(new String[] {"All", "UNPAID", "PARTIALLY_PAID", "PAID"});
    private final ListTableModel<Invoice> invoices;
    private final JTable invoiceTable;
    private final ListTableModel<InvoiceItem> itemModel = new ListTableModel<>(
            new String[] {"Item", "Qty", "Unit price", "Line total"},
            i -> new Object[] {i.getDescription(), i.getQuantity(), money(i.getUnitPrice()), money(i.total())});
    private final ListTableModel<Payment> paymentModel = new ListTableModel<>(
            new String[] {"Paid on", "Amount", "Received by"},
            p -> new Object[] {p.getTime().format(WHEN), money(p.getAmount()), p.getReceivedBy()});
    private final JLabel totals = new JLabel(" ");
    private final JLabel unpaid = new JLabel(" ");
    private final JSpinner payAmount = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 1_000_000.0, 50.0));

    /** receivedBy is the logged-in accountant's name, stored on each payment. */
    public BillingPanel(BillingService billing, String receivedBy) {
        this.billing = billing;
        this.receivedBy = receivedBy;
        visits = new ListTableModel<>(new String[] {"Consultation", "Date", "Patient", "Diagnosis"},
                c -> new Object[] {c.getId(), c.getTime() == null ? "" : c.getTime().format(WHEN),
                        patientName(c.getPatientId()), c.getDiagnosis()});
        invoices = new ListTableModel<>(new String[] {"Invoice", "Date", "Patient", "Total", "Paid", "Balance", "Status"},
                i -> new Object[] {i.getId(), i.getCreated().format(WHEN), patientName(i.getPatientId()),
                        money(i.total()), money(i.paid()), money(i.balance()), i.getStatus()});
        visitTable = new JTable(visits);
        invoiceTable = new JTable(invoices);
        visitTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        invoiceTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        invoiceTable.setRowSorter(new TableRowSorter<>(invoices));
        invoiceTable.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) showSelected(); });
        filter.addActionListener(e -> refresh());
        narrow(serviceQty, 3); narrow(servicePrice, 6); narrow(discount, 4); narrow(payAmount, 8);

        setLayout(new BorderLayout(Theme.GAP, Theme.GAP));
        setBorder(BorderFactory.createEmptyBorder(Theme.GAP, Theme.GAP, Theme.GAP, Theme.GAP));
        setBackground(Theme.BACKGROUND);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, buildNewInvoice(), buildInvoices());
        split.setResizeWeight(0.45);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);
        refresh();
    }

    private JPanel buildNewInvoice() {
        JButton addService = new JButton("Add service");
        addService.addActionListener(e -> Theme.safely(this, this::addService));
        JButton create = Theme.primaryButton("Create invoice");
        create.addActionListener(e -> Theme.safely(this, this::createInvoice));

        JPanel serviceRow = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.GAP / 2, 0));
        serviceRow.setOpaque(false);
        serviceRow.add(new JLabel("Service")); serviceRow.add(serviceName);
        serviceRow.add(new JLabel("Qty")); serviceRow.add(serviceQty);
        serviceRow.add(new JLabel("Price")); serviceRow.add(servicePrice);
        serviceRow.add(addService);

        JPanel discountRow = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.GAP / 2, 0));
        discountRow.setOpaque(false);
        discountRow.add(new JLabel("Discount %")); discountRow.add(discount);
        discountRow.add(new JLabel("Reason")); discountRow.add(discountReason);
        discountRow.add(create);

        JPanel form = new JPanel(new BorderLayout(0, Theme.GAP / 2));
        form.setOpaque(false);
        form.add(serviceRow, BorderLayout.NORTH);
        form.add(new JScrollPane(new JTable(extraModel)), BorderLayout.CENTER);
        form.add(discountRow, BorderLayout.SOUTH);

        JPanel row = new JPanel(new GridLayout(1, 2, Theme.GAP, 0));
        row.setOpaque(false);
        row.add(Theme.card("Visits waiting for an invoice", new JScrollPane(visitTable)));
        row.add(Theme.card("New invoice", form));
        return row;
    }

    private JPanel buildInvoices() {
        JPanel filterRow = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.GAP, 0));
        filterRow.setOpaque(false);
        filterRow.add(new JLabel("Show")); filterRow.add(filter); filterRow.add(unpaid);

        JPanel list = new JPanel(new BorderLayout(0, Theme.GAP / 2));
        list.setOpaque(false);
        list.add(filterRow, BorderLayout.NORTH);
        list.add(new JScrollPane(invoiceTable), BorderLayout.CENTER);

        JButton pay = Theme.primaryButton("Record payment");
        pay.addActionListener(e -> Theme.safely(this, this::recordPayment));
        JPanel payRow = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.GAP / 2, 0));
        payRow.setOpaque(false);
        payRow.add(new JLabel("Amount")); payRow.add(payAmount); payRow.add(pay);

        JPanel detailTables = new JPanel(new GridLayout(2, 1, 0, Theme.GAP / 2));
        detailTables.setOpaque(false);
        detailTables.add(new JScrollPane(new JTable(itemModel)));
        detailTables.add(new JScrollPane(new JTable(paymentModel)));

        JPanel detail = new JPanel(new BorderLayout(0, Theme.GAP / 2));
        detail.setOpaque(false);
        totals.setFont(Theme.BODY);
        detail.add(totals, BorderLayout.NORTH);
        detail.add(detailTables, BorderLayout.CENTER);
        detail.add(payRow, BorderLayout.SOUTH);

        JPanel row = new JPanel(new GridLayout(1, 2, Theme.GAP, 0));
        row.setOpaque(false);
        row.add(Theme.card("Invoices", list));
        row.add(Theme.card("Items and payments", detail));
        return row;
    }

    private void addService() {
        String desc = serviceName.getText().trim();
        if (desc.isEmpty()) { Theme.showResult(this, Result.fail("Type the service name first."), ""); return; }
        extras.add(new InvoiceItem(desc, (Integer) serviceQty.getValue(), ((Number) servicePrice.getValue()).doubleValue()));
        extraModel.setRows(extras);
        serviceName.setText("");
    }

    private void createInvoice() {
        int row = visitTable.getSelectedRow();
        Consultation c = row < 0 ? null : visits.rowAt(row);
        if (c == null) { Theme.showResult(this, Result.fail("Select a visit to invoice."), ""); return; }
        Result<Invoice> r = billing.createInvoice(c.getId(), extras,
                ((Number) discount.getValue()).doubleValue(), discountReason.getText());
        Theme.showResult(this, r, r.isOk() ? "Invoice " + r.value().getId() + " created, total " + money(r.value().total()) + "." : "");
        if (r.isOk()) {
            extras.clear();
            extraModel.setRows(extras);
            discount.setValue(0.0);
            discountReason.setText("");
            refresh();
        }
    }

    private void recordPayment() {
        Invoice inv = selectedInvoice();
        if (inv == null) { Theme.showResult(this, Result.fail("Select an invoice first."), ""); return; }
        double amount = ((Number) payAmount.getValue()).doubleValue();
        Result<Void> r = billing.recordPayment(inv.getId(), amount, receivedBy);
        Theme.showResult(this, r, "Payment of " + money(amount) + " recorded.");
        if (r.isOk()) { payAmount.setValue(0.0); refresh(); }
    }

    private Invoice selectedInvoice() {
        int row = invoiceTable.getSelectedRow();
        return row < 0 ? null : invoices.rowAt(invoiceTable.convertRowIndexToModel(row));
    }

    private void showSelected() {
        Invoice inv = selectedInvoice();
        if (inv == null) {
            itemModel.setRows(List.of());
            paymentModel.setRows(List.of());
            totals.setText("Select an invoice to see its items and payments.");
            return;
        }
        itemModel.setRows(inv.getItems());
        paymentModel.setRows(inv.getPayments());
        totals.setText("<html>Subtotal " + money(inv.subtotal()) + " &nbsp; Discount " + money(inv.getDiscount())
                + " (" + inv.getDiscountNote() + ")<br><b>Total " + money(inv.total()) + "</b> &nbsp; Paid "
                + money(inv.paid()) + " &nbsp; <b>Balance " + money(inv.balance()) + "</b></html>");
    }

    private String patientName(String id) {
        Patient p = billing.patient(id);
        return p == null ? id : p.getName();
    }

    private static String money(double v) { return String.format("%.2f", v); }

    private static void narrow(JSpinner s, int columns) {
        ((JSpinner.DefaultEditor) s.getEditor()).getTextField().setColumns(columns);
    }

    /** Reloads both tables from the service, keeping the filter. */
    public void refresh() {
        visits.setRows(billing.uninvoiced());
        String f = (String) filter.getSelectedItem();
        invoices.setRows(billing.invoices("All".equals(f) ? null : InvoiceStatus.valueOf(f)));
        unpaid.setText("Unpaid balances: " + money(billing.unpaidTotal()) + " EGP");
        unpaid.setForeground(billing.unpaidTotal() > 0 ? Theme.WARNING : Theme.MUTED);
        showSelected();
    }
}
