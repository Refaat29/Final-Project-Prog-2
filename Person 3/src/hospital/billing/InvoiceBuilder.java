package hospital.billing;

import hospital.model.Invoice;
import hospital.model.InvoiceItem;
import hospital.model.Result;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Builder pattern: an invoice is made of a varying number of lines and an optional
 * discount, and must be checked as a whole before it exists. Lines are added step by
 * step, and build() validates everything once and returns a Result instead of throwing.
 */
public class InvoiceBuilder {
    private final String id, consultationId, patientId;
    private final List<InvoiceItem> items = new ArrayList<>();
    private double discountPercent;
    private String discountReason = "";
    private String error;

    public InvoiceBuilder(String id, String consultationId, String patientId) {
        this.id = id;
        this.consultationId = consultationId;
        this.patientId = patientId;
    }

    public InvoiceBuilder item(String description, int quantity, double unitPrice) {
        if (error != null) return this;
        if (description == null || description.isBlank()) error = "Every invoice line needs a description.";
        else if (quantity < 1) error = "Quantity for \"" + description + "\" must be at least 1.";
        else if (!Double.isFinite(unitPrice) || unitPrice < 0) error = "Price for \"" + description + "\" can't be negative.";
        else items.add(new InvoiceItem(description.trim(), quantity, round(unitPrice)));
        return this;
    }

    public InvoiceBuilder discountPercent(double percent, String reason) {
        discountPercent = percent;
        discountReason = reason == null ? "" : reason.trim();
        return this;
    }

    public Result<Invoice> build() {
        if (error != null) return Result.fail(error);
        if (items.isEmpty()) return Result.fail("An invoice needs at least one line.");
        if (!Double.isFinite(discountPercent) || discountPercent < 0 || discountPercent > 100)
            return Result.fail("Discount must be between 0 and 100 percent.");
        if (discountPercent > 0 && discountReason.isEmpty())
            return Result.fail("Give a reason for the discount.");
        double subtotal = items.stream().mapToDouble(InvoiceItem::total).sum();
        double discount = round(subtotal * discountPercent / 100.0);
        String note = discountPercent > 0 ? fmt(discountPercent) + "% " + discountReason : "No discount";
        return Result.ok(new Invoice(id, consultationId, patientId, items, discount, note, LocalDateTime.now()));
    }

    static double round(double money) { return Math.round(money * 100.0) / 100.0; }

    private static String fmt(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
