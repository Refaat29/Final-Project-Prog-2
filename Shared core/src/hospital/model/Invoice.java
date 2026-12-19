package hospital.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Invoice implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id, consultationId, patientId, discountNote;
    private final List<InvoiceItem> items;
    private final double discount;
    private final LocalDateTime created;
    private InvoiceStatus status = InvoiceStatus.UNPAID;
    private final List<Payment> payments = new ArrayList<>();

    public Invoice(String id, String consultationId, String patientId, List<InvoiceItem> items,
                   double discount, String discountNote, LocalDateTime created) {
        this.id = id; this.consultationId = consultationId; this.patientId = patientId;
        this.items = List.copyOf(items); this.discount = discount; this.discountNote = discountNote; this.created = created;
    }
    public String getId() { return id; }
    public String getConsultationId() { return consultationId; }
    public String getPatientId() { return patientId; }
    public List<InvoiceItem> getItems() { return items; }
    public double getDiscount() { return discount; }
    public String getDiscountNote() { return discountNote; }
    public LocalDateTime getCreated() { return created; }
    public InvoiceStatus getStatus() { return status; }
    public List<Payment> getPayments() { return payments; }
    public void setStatus(InvoiceStatus status) { this.status = status; }

    public double subtotal() { return items.stream().mapToDouble(InvoiceItem::total).sum(); }
    public double total() { return subtotal() - discount; }
    public double paid() { return payments.stream().mapToDouble(Payment::getAmount).sum(); }
    public double balance() { return total() - paid(); }
}
