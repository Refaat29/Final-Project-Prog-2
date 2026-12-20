# Discussion briefing: Smart Hospital Management System

## 1. The 30-second pitch

A desktop app (Java Swing) for a hospital. Five roles log in: **Admin, Receptionist, Doctor,
Pharmacist, Accountant**. Each one sees only their own screens. One patient visit goes through
everyone:

> Reception registers the patient and books an appointment → patient checks in and gets a queue
> token → doctor calls them, writes the consultation and prescribes → pharmacist dispenses the
> medicine → accountant makes the invoice and takes payment → dashboard and reports update live.

All data is in memory in one object (`HospitalData`) and autosaved to `hospital.dat` after every change.

## 2. How the code is split (who did what)

| Part | Package | Main classes |
|---|---|---|
| **Shared core** | `hospital.model`, `hospital.ui` | `Patient`, `Doctor`, `Appointment`, `Consultation`, `Prescription`, `Medication`, `Invoice`, `Payment`, `User`, `HospitalData`, `Result`, `EventBus`, `Permissions`, `Theme` |
| **Person 1**: records + consultation | `hospital.records` | `RecordsManager`, `ConsultationManager`, `RecordsProxy`, `ConsultationProxy`, screens `PatientsPanel`, `DoctorsPanel`, `ConsultationPanel` |
| **Person 2**: appointments + queue | `hospital.service` | `ClinicManager`, `ClinicProxy`, `AppointmentCommand`, `QueueOrder` / `ArrivalOrder` / `PriorityFirstOrder`, screens `AppointmentsPanel`, `AppointmentWeekGrid`, `QueuePanel` |
| **Person 3**: pharmacy + billing | `hospital.billing` | `PharmacyManager`, `BillingManager`, `PharmacyProxy`, `BillingProxy`, `InvoiceBuilder`, screens `InventoryPanel`, `DispensePanel`, `BillingPanel` |
| **Person 4**: app shell | `hospital.app`, `hospital.Main` | `AuthService`, `LoginFrame`, `MainFrame`, `DashboardPanel`, `ReportsPanel`, `UsersPanel`, `ReportService`, storage (`FileDataStore`, `BackupDataStore`, `AutoSaver`) |

**Every module has the same 3-layer shape** (say this, it's the key architecture point):

```
Screen (Panel)  →  Service interface  →  Proxy (checks permission)  →  Manager (the real rules)  →  HospitalData
                                                                              ↓
                                                                          EventBus.publish(...)
```

- **Interface** (`RecordsService`, `ClinicService`, `PharmacyService`, `BillingService`, `ConsultationService`): what the screen is allowed to call.
- **Proxy**: same interface; checks `Permissions.allowed(user, action)` first, then forwards to the manager.
- **Manager**: validates input, changes the data inside `synchronized (data) { ... }`, publishes an event, returns a `Result`.

## 3. How it's connected (what I did today)

Three small classes in `Person 4/SmartHospital/SmartHospital/src/hospital/` do the wiring:

1. **`app/HospitalSystem`** (Singleton + Facade): created once. Loads data from disk
   (`BackupDataStore` around `FileDataStore`), starts `AutoSaver`, and creates **one manager per
   module**, all sharing the same `HospitalData` and `EventBus`.
2. **`app/gui/ScreenFactory`** (Factory): for the logged-in user, wraps every manager in its
   **proxy for that user**, and `create("Queue")` returns the finished screen.
3. **`Main`**: `HospitalSystem.getInstance()`, show `LoginFrame`; on login, give `MainFrame` the
   factory's screens. `MainFrame` shows only that role's sidebar buttons, and each time you open a
   screen it calls its `refresh()` so it shows fresh data.

Screens per role (from `MainFrame.SCREENS`):

| Role | Screens |
|---|---|
| Admin | Dashboard, Patients, Doctors, Appointments, Queue, Inventory, Billing, Reports, Users |
| Receptionist | Dashboard, Patients, Appointments, Queue |
| Doctor | Dashboard, Appointments, Queue, Consultation |
| Pharmacist | Dashboard, Dispense, Inventory |
| Accountant | Dashboard, Billing, Reports |

Build from the repo root: `build.bat run` (Windows) or `./build.sh run`. Tests: `build.bat test`.
All 4 test files pass: RecordsTest 142, ClinicTest 28, BillingTest 84, AppTest 53 checks.

Small changes needed to make it fit together: the shared `Theme` got `SIDEBAR`, `TEXT` and
`install()`, and `EventBus` got `unsubscribe()` (Person 4's screens used them but the shared core
didn't have them yet).

## 4. Design patterns (they WILL ask)

| Pattern | Where | Why, in one line |
|---|---|---|
| **Proxy** | `RecordsProxy`, `ConsultationProxy`, `ClinicProxy`, `PharmacyProxy`, `BillingProxy` | Permission check in one place per module; screens can't skip it. `ConsultationProxy` also checks a doctor only touches **their own** appointments. |
| **Builder** | `InvoiceBuilder` | An invoice has a variable number of lines (consultation fee, each medicine, extra services) plus a discount; `build()` validates everything once and returns a `Result`. |
| **Strategy** | `QueueOrder` (interface, a `Comparator<Appointment>`), `ArrivalOrder`, `PriorityFirstOrder` | Change how the waiting queue is sorted at runtime with `setQueueOrder(...)`, without touching the queue code. |
| **Command** | `AppointmentCommand.Book / Cancel / Reschedule` | Each change is an object with `execute()` and `undo()`; the manager keeps a history, so **Undo last change** works. |
| **Observer** | `EventBus`, `HospitalListener` | Managers `publish` events; the dashboard, status bar, queue screen and `AutoSaver` listen. Modules don't need to know about each other. |
| **Decorator** | `BackupDataStore` wraps `FileDataStore` (both implement `DataStore`) | Adds a `.bak` backup without changing the file store. If `hospital.dat` is corrupt, it loads the backup. |
| **Singleton** | `HospitalSystem.getInstance()` (private constructor) | The app must have exactly ONE database and ONE event bus; two copies would mean screens that don't see each other's changes. |
| **Facade** | `HospitalSystem` | One simple object in front of storage, autosave and the five managers; `Main` doesn't need to know how they are built. |
| **Factory** | `ScreenFactory.create(name)` | Building a screen means picking the right service and wrapping it in the user's proxy; that logic lives in one place. |

## 5. Other things to explain confidently

- **`Result<T>` instead of exceptions** for user mistakes: every service method returns `Result.ok(value)` or `Result.fail("message for the user")`. Screens show it with `Theme.showResult`. Exceptions are kept for real failures (e.g. `StorageException`).
- **Thread safety**: all changes run inside `synchronized (data)`. `BillingTest` runs 10 threads dispensing at once and checks stock never goes wrong.
- **Autosave on a background thread** (`AutoSaver`): any event queues one save on a single worker thread, so the UI never freezes. If saving fails it publishes `SAVE_FAILED` (shown in red in the status bar) and retries every 5 s. On exit a shutdown hook saves once more.
- **Appointment state machine** (`AppointmentStatus.canMoveTo`): BOOKED → CHECKED_IN → IN_PROGRESS → COMPLETED; BOOKED/CHECKED_IN can be CANCELLED or NO_SHOW. The rule is written in one place and both Person 1 and 2 use it.
- **Queue tokens**: check-in gives the next token number for that day; priority patients can jump ahead when the `PriorityFirstOrder` strategy is active.
- **Prescriptions**: PENDING → (partially) DISPENSED or REJECTED with a reason. Dispensing checks stock and never leaves things half done.
- **Invoice** = consultation fee (from the doctor) + every non-rejected prescription line + extra services − discount %. One invoice per consultation. Payments can be partial; status becomes PAID when the balance reaches 0.
- **Passwords** are stored as SHA-256 hashes (honest limitation: no salt). The last active admin can't be deactivated.

## 6. Live demo script (5 minutes)

1. `build.bat run`. Log in `admin / admin123`.
2. **Doctors** → add a doctor (department, hours, slot length, fee). **Patients** → add a patient.
3. **Users** → add user role DOCTOR with that doctor's id (shown in the Doctors table, like `D1001`), password of your choice.
4. **Appointments** → pick the patient + doctor, time, Book. Show **Undo last change** (Command), then book again.
5. **Queue** → check the patient in (token number). Switch queue order to priority (Strategy).
6. Log out → log in as the doctor → **Queue**: call next → **Consultation**: fill symptoms/diagnosis, prescribe a medicine (add it first in Inventory as admin/pharmacist if needed), complete.
7. Log in `pharmacy / pharmacy123` → **Dispense** the prescription; **Inventory** shows the stock drop / low-stock badge.
8. Log in `accounts / accounts123` → **Billing**: create the invoice (Builder), add a discount, record a payment.
9. **Dashboard / Reports**: numbers updated (Observer). Mention autosave to `hospital.dat`.
10. Show a permission refusal: as receptionist you have no Dispense screen at all, and even if a screen tried, the proxy returns "not allowed" (covered in tests).

## 7. Likely questions with short answers

- **Why proxies instead of `if (role == …)` in every screen?** One place per module, impossible to forget, and testable without the GUI.
- **Why an EventBus?** Loose coupling: billing doesn't know the dashboard exists, but the dashboard still updates.
- **Why `Result` and not exceptions?** Wrong input is expected, not exceptional; the message is written for the user and the caller is forced to check it.
- **What happens if two users change data at once?** One app instance, but threads (autosave, tests with 10 threads) are safe because every change locks `data`.
- **What if the save file is damaged?** `BackupDataStore` loads `hospital.bak` and the app warns you; a damaged file never overwrites the good backup (tested).
- **How did you test?** Plain Java test mains, one per module: normal, invalid and boundary cases, unauthorized access through the proxies, concurrency. `AllTests` runs them all.
- **Limitations?** Unsalted SHA-256, one data file so one app instance at a time, in-memory data (fine for a clinic-sized dataset).

## 8. Repo map, if they open the code

- Run/tests: `build.bat`, `build.sh` (repo root)
- Wiring: `Person 4/SmartHospital/SmartHospital/src/hospital/Main.java`
- Sidebar per role: `.../src/hospital/app/gui/MainFrame.java`
- Who may do what: `Shared core/src/hospital/model/Permissions.java`
- Diagrams: `UMls/` (class, use case, sequences, patterns)
- Unused leftovers (don't get caught by them): `Person 2/model/` and Person 4's own copy of `model`/`ui` are older copies; the build uses `Shared core/`.
