# Person 3: Pharmacy and billing

Package `hospital.billing`, built only on the shared core (`hospital.model`, `hospital.ui`).

| File | What it is |
|---|---|
| `PharmacyService`, `BillingService` | Interfaces the screens use (two small interfaces, one per role) |
| `PharmacyManager`, `BillingManager` | The rules; every change runs inside `synchronized (data)` and returns a `Result` |
| `PharmacyProxy`, `BillingProxy` | Proxy pattern: check `Permissions` for the logged-in user, then delegate |
| `InvoiceBuilder` | Builder pattern: fee, medication and service lines plus a discount, validated once in `build()` |
| `gui/InventoryPanel` | Stock table with low-stock badges, add medication, add stock |
| `gui/DispensePanel` | Pending prescriptions, full or partial dispensing, reject with a reason |
| `gui/BillingPanel` | Visits waiting for an invoice, extra services, discount, payments and history |
| `gui/BillingDemo` | Opens the three screens alone with sample data |

## Build and test (from the repo root)

```
javac -d out "Shared core/src/hospital/model/"*.java "Shared core/src/hospital/ui/"*.java "Person 3/src/hospital/billing/"*.java "Person 3/src/hospital/billing/gui/"*.java "Person 3/test/hospital/BillingTest.java"
java -cp out hospital.BillingTest
java -cp out hospital.billing.gui.BillingDemo
```

`BillingTest` covers normal, invalid and boundary cases for every rule, the unauthorized-operation scenario through the proxies, a failed dispense leaving nothing half done, and 10 threads dispensing at once.

## Wiring in MainFrame

```java
PharmacyService pharmacy = new PharmacyProxy(new PharmacyManager(data, events), user);
BillingService billing = new BillingProxy(new BillingManager(data, events), user);
new InventoryPanel(pharmacy);  new DispensePanel(pharmacy);  new BillingPanel(billing, user.getFullName());
```

Each panel has a public `refresh()` to call when its screen is shown or an event arrives.
