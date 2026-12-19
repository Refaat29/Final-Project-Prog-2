package hospital.billing;

import hospital.model.Action;
import hospital.model.Consultation;
import hospital.model.Invoice;
import hospital.model.InvoiceItem;
import hospital.model.InvoiceStatus;
import hospital.model.Patient;
import hospital.model.Permissions;
import hospital.model.Result;
import hospital.model.User;
import java.util.List;

/** Proxy: same interface as the real service; checks Permissions first, then delegates. */
public class BillingProxy implements BillingService {
    private final BillingService real;
    private final User user;

    public BillingProxy(BillingService real, User user) {
        this.real = real;
        this.user = user;
    }

    private boolean can() { return Permissions.allowed(user, Action.BILL); }

    private static <T> Result<T> denied(String what) {
        return Result.fail("You are not allowed to " + what + ".");
    }

    @Override
    public List<Consultation> uninvoiced() { return can() ? real.uninvoiced() : List.of(); }

    @Override
    public Result<Invoice> createInvoice(String consultationId, List<InvoiceItem> extraServices,
                                         double discountPercent, String discountReason) {
        if (!can()) return denied("create invoices");
        return real.createInvoice(consultationId, extraServices, discountPercent, discountReason);
    }

    @Override
    public Result<Void> recordPayment(String invoiceId, double amount, String receivedBy) {
        if (!can()) return denied("record payments");
        return real.recordPayment(invoiceId, amount, receivedBy);
    }

    @Override
    public List<Invoice> invoices(InvoiceStatus filter) { return can() ? real.invoices(filter) : List.of(); }

    @Override
    public double unpaidTotal() { return can() ? real.unpaidTotal() : 0; }

    @Override
    public Patient patient(String id) { return can() ? real.patient(id) : null; }
}
