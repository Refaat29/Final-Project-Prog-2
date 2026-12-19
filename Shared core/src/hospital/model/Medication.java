package hospital.model;

import java.io.Serializable;

public class Medication implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id, name;
    private int quantity, reorderLevel;
    private double unitPrice;

    public Medication(String id, String name, int quantity, int reorderLevel, double unitPrice) {
        this.id = id; this.name = name; this.quantity = quantity; this.reorderLevel = reorderLevel; this.unitPrice = unitPrice;
    }
    public String getId() { return id; }
    public String getName() { return name; }
    public int getQuantity() { return quantity; }
    public int getReorderLevel() { return reorderLevel; }
    public double getUnitPrice() { return unitPrice; }
    public boolean isLowStock() { return quantity <= reorderLevel; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public void setReorderLevel(int reorderLevel) { this.reorderLevel = reorderLevel; }
    public void setUnitPrice(double unitPrice) { this.unitPrice = unitPrice; }
}
