package hospital.billing;

import hospital.model.Consultation;
import hospital.model.Invoice;
import hospital.model.InvoiceItem;
import hospital.model.InvoiceStatus;
import hospital.model.Patient;
import hospital.model.Result;
import java.util.List;

/** What the accountant can do: invoices and payments. */
public interface BillingService {
    List<Consultation> uninvoiced();
    Result<Invoice> createInvoice(String consultationId, List<InvoiceItem> extraServices,
                                  double discountPercent, String discountReason);
    Result<Void> recordPayment(String invoiceId, double amount, String receivedBy);
    /** filter null means all invoices. Newest first. */
    List<Invoice> invoices(InvoiceStatus filter);
    double unpaidTotal();
    Patient patient(String id);
}
