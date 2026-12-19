package hospital.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Invoice implements Serializable {
    private final String id, consultationId, patientId, discountNote;
    private final List<InvoiceItem> items;
    private final double discount;
    private final LocalDateTime created;
    private final List<Payment> payments = new ArrayList<>();
    private InvoiceStatus status = InvoiceStatus.UNPAID;

    public Invoice(String id, String consultationId, String patientId, List<InvoiceItem> items,
                   double discount, String discountNote, LocalDateTime created) {
        this.id = id; this.consultationId = consultationId; this.patientId = patientId;
        this.items = items; this.discount = discount; this.discountNote = discountNote; this.created = created;
    }

    public double subtotal() { double s = 0; for (InvoiceItem i : items) s += i.total(); return s; }
    public double total() { return subtotal() - discount; }
    public double paid() { double s = 0; for (Payment p : payments) s += p.getAmount(); return s; }
    public double balance() { return total() - paid(); }

    public String getId() { return id; }
    public String getConsultationId() { return consultationId; }
    public String getPatientId() { return patientId; }
    public List<InvoiceItem> getItems() { return items; }
    public double getDiscount() { return discount; }
    public String getDiscountNote() { return discountNote; }
    public LocalDateTime getCreated() { return created; }
    public List<Payment> getPayments() { return payments; }
    public InvoiceStatus getStatus() { return status; }
    public void setStatus(InvoiceStatus status) { this.status = status; }
}
