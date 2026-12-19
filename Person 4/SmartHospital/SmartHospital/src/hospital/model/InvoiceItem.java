package hospital.model;

import java.io.Serializable;

public class InvoiceItem implements Serializable {
    private final String description;
    private final int quantity;
    private final double unitPrice;

    public InvoiceItem(String description, int quantity, double unitPrice) {
        this.description = description; this.quantity = quantity; this.unitPrice = unitPrice;
    }

    public double total() { return quantity * unitPrice; }

    public String getDescription() { return description; }
    public int getQuantity() { return quantity; }
    public double getUnitPrice() { return unitPrice; }
}
