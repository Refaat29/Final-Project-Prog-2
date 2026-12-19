package hospital.model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class Payment implements Serializable {
    private static final long serialVersionUID = 1L;
    private final double amount;
    private final LocalDateTime time;
    private final String receivedBy;

    public Payment(double amount, LocalDateTime time, String receivedBy) {
        this.amount = amount; this.time = time; this.receivedBy = receivedBy;
    }
    public double getAmount() { return amount; }
    public LocalDateTime getTime() { return time; }
    public String getReceivedBy() { return receivedBy; }
}
