# Person 2 briefing: Appointments and Queue (the Clinic module)

Read top to bottom: **1. overview → 2. simple view → 3. your two patterns in depth → 4. the rest of
your code → 5. questions → 6. the UML → 7. your teammates in one line each.**

---

## 1. Overview (say this first, about 30 seconds)

> "I built the clinic module: everything between a patient being registered and the doctor seeing
> them. Reception **books** an appointment on a doctor's free slot, can **reschedule** or **cancel** it,
> and can **undo** the last change. On the day, the patient **checks in** and gets a **queue token**.
> The doctor then **calls the next** patient, and the queue can be ordered **by arrival** or
> **priority first**. I used the **Command** pattern for book, cancel and reschedule so undo works,
> the **Strategy** pattern for the queue order, and a **Proxy** for permissions. My package is
> `hospital.service`."

Your folder: `Person 2/`

| File | What it is (one line) |
|---|---|
| `service/ClinicService.java` | The **interface**: the list of everything the clinic can do |
| `service/ClinicManager.java` | The **real logic**: all the rules, implements `ClinicService` |
| `service/ClinicProxy.java` | **Proxy**: checks the user's permission, then forwards to the manager |
| `service/AppointmentCommand.java` | **Command**: `Book`, `Cancel`, `Reschedule`, each with `execute()` and `undo()` |
| `service/QueueOrder.java` | **Strategy** interface: "how to sort the waiting queue" |
| `service/ArrivalOrder.java` | Strategy 1: first to check in, first seen |
| `service/PriorityFirstOrder.java` | Strategy 2: priority patients first, then by token |
| `gui/AppointmentsPanel.java` | Appointments screen: book, reschedule, cancel, undo, search, filter |
| `gui/AppointmentWeekGrid.java` | The time × day grid on that screen showing busy and free slots |
| `gui/QueuePanel.java` | Queue screen: check in, call next, no-show, switch the queue order |
| `test/hospital/ClinicTest.java` | 28 checks: normal, invalid, undo, strategies, proxy refusals |
| `model/` | An **old draft**, not used. The build uses `Shared core/`. If asked: "early draft before we agreed on the shared model" |

---

## 2. Simple view (how to think about it)

Picture a **real hospital reception desk**:

- **`ClinicManager`** is the receptionist who knows every rule ("that slot is taken", "the doctor
  finishes at 5").
- **`ClinicProxy`** is the security guard at the desk: "are you allowed to ask for this?" If not,
  he says no and the receptionist never hears the request.
- **Command objects** are the **paper forms** the receptionist files: "Book Ali with Dr Sara at
  10:00". The forms are kept in a pile (`history`), and **undo** takes the top form off the pile and
  reverses it.
- **Strategy** is the **sign on the waiting room wall** that says how people are called: "first come,
  first served" or "emergencies first". You swap the sign; the person calling names doesn't change.

How a request flows (every module in the project works the same way):

```
AppointmentsPanel ──► ClinicProxy ──► ClinicManager ──► HospitalData (the shared data)
  (the screen)        (permission?)    (the rules)        └► EventBus.publish(...)  → dashboard, autosave update
```

Every method returns a `Result`: either `ok(value)` or `fail("message for the user")`. The screen
just shows the message. There are no exceptions for normal user mistakes.

### Appointment life cycle (state machine, `AppointmentStatus.canMoveTo`)

```
BOOKED ──check in──► CHECKED_IN ──call next──► IN_PROGRESS ──doctor completes──► COMPLETED
  │                     │                          │
  ├─► CANCELLED         ├─► CANCELLED              └─► NO_SHOW
  └─► NO_SHOW           └─► NO_SHOW
```
COMPLETED, CANCELLED and NO_SHOW are final. The allowed moves are written in **one** place, the
`canMoveTo` method, so my module and Person 1's consultation module can't disagree.

---

## 3. Your two patterns, mastered

### 3a. Strategy: the queue order

**Definition (say it like this):** *"Strategy puts a family of interchangeable algorithms behind
one interface, so you can switch which one is used at runtime without changing the code that uses
it."*

**In your code:**

```java
public interface QueueOrder extends Comparator<Appointment> {   // the strategy interface
    String name();
}
public final class ArrivalOrder implements QueueOrder { ... }    // concrete strategy 1
public final class PriorityFirstOrder implements QueueOrder { ... } // concrete strategy 2
```

Inside `ClinicManager` (the **context**, the class that uses the strategy):

```java
private QueueOrder queueOrder = new PriorityFirstOrder();   // default strategy

public List<Appointment> queue(String doctorId) {
    ... collect CHECKED_IN appointments ...
    waiting.sort(queueOrder);            // ← it just uses whatever strategy is set
    return waiting;
}

public Result<Void> setQueueOrder(QueueOrder order) {   // ← switch at runtime
    queueOrder = order;
    events.publish("QUEUE", "Queue order changed to " + order.name());
    ...
}
```

`QueuePanel` has a dropdown ("Priority first" / "Arrival time"). Picking one calls
`clinic.setQueueOrder(new ArrivalOrder())`.

**Why it's a good fit:** `queue()` and `callNext()` never change. To add a new rule (say "oldest
patient first"), you write **one new class** that implements `QueueOrder`, and nothing else is
touched. That's the **Open/Closed principle**: open for extension, closed for modification.

**Why it extends `Comparator`:** sorting already takes a `Comparator`, so a strategy plugs straight
into `List.sort()`. It's a natural fit, not a forced one.

**Tie-breaks (shows you read it):** both strategies break ties by token number, then by
appointment id, so the order is always the same (deterministic). `ArrivalOrder` compares
`checkInTime`, and `PriorityFirstOrder` puts `isPriority()` first.

### 3b. Command: book / cancel / reschedule with undo

**Definition:** *"Command turns a request into an object. Because the action is an object, you
can store it, keep a history, and undo it."*

The four roles of Command, mapped to your code (they love this):

| Role | In your code |
|---|---|
| **Command** interface | `AppointmentCommand<T>` with `execute()` and `undo()` |
| **Concrete commands** | `Book`, `Cancel`, `Reschedule` (nested classes) |
| **Invoker** (runs commands and keeps the history) | `ClinicManager.execute(...)` and `history` (a `Deque`, used as a stack) |
| **Receiver** (does the real work) | `ClinicManager`'s package-private methods `bookNow`, `cancelNow`, `rescheduleNow`, `undoBooking`, ... |

```java
public Result<Void> cancel(String id) {
    return execute(new AppointmentCommand.Cancel(this, id));   // wrap the request in an object
}

private <T> Result<T> execute(AppointmentCommand<T> command) {
    Result<T> result = command.execute();
    if (result.isOk()) history.push(command);    // only SUCCESSFUL changes can be undone
    return result;
}

public Result<Void> undo() {
    if (history.isEmpty()) return Result.fail("There is no appointment change to undo.");
    return history.pop().undo();                 // last in, first out
}
```

**Each command remembers what it needs to reverse itself:**
- `Book` remembers the appointment it created, so undo **removes** it.
- `Cancel` remembers the **old status** (BOOKED or CHECKED_IN), so undo **puts it back**.
- `Reschedule` remembers the **old start time**, so undo **moves it back**.

**The smart part (guarded undo), mention it:** undo first checks that nothing has changed since.
- You can't undo a booking once the patient has **checked in**. (The test checks this: "undo
  refuses to remove a booking that was checked in".)
- You can't undo a reschedule if someone has since **taken the old slot**.

If the check fails, undo returns `Result.fail("Cannot undo: ...")` and the data stays unchanged.

**Why Command and not just "save the old value":** each kind of change knows its own undo, the
manager doesn't need a big `if/else` for every change type, and adding a new undoable action means
adding one new command class.

### 3c. Proxy (shared by everyone, but you have your own: `ClinicProxy`)

*"The Proxy has the same interface as the real object and controls access to it."*
`ClinicProxy implements ClinicService`, holds the `real` service plus the `user`, and every method
does this:

```java
if (!allowed(Action.MANAGE_APPOINTMENTS)) return denied("book appointments");
return real.book(patientId, doctorId, start);
```

- Book, reschedule, cancel, undo, check in, no-show: `MANAGE_APPOINTMENTS` (Admin, Receptionist).
- Queue, call next, change the queue order: `CALL_PATIENTS` (Admin, Receptionist, Doctor).
- Read-only lists: refused actions return an **empty list**, and the screen still works.

The screen can't tell whether it's talking to the proxy or the real manager: same interface.

---

## 4. The rest of your logic (the engineering details)

**Booking rules** (`slotProblem` in `ClinicManager`). A slot is refused if:
1. the time isn't in the future,
2. it isn't on the doctor's **slot grid** (e.g. 30-minute slots from 09:00 → 09:00, 09:30, ...),
3. it would **end after** the doctor's working hours,
4. it **overlaps** another active appointment of that doctor (BOOKED, CHECKED_IN or IN_PROGRESS).

Overlap test: `start < existingEnd && existingStart < end`, the standard interval overlap check.

**Book by department:** `bookInDepartment` tries every active doctor in that department and books
the **first one who is free** at that time.

**Free slots:** `freeSlots(doctor, day)` steps through the working day slot by slot and keeps the
future ones with no overlap. The week grid uses this to show free vs busy.

**Check-in and tokens:** `checkIn` only works on BOOKED appointments. The token is **the highest
token that doctor gave today + 1**, so every doctor's queue starts at 1 each day. It records
`checkInTime` (used by `ArrivalOrder`) and the `priority` flag (used by `PriorityFirstOrder`).

**Call next:** `callNext` takes the first appointment in the sorted queue and moves it to
IN_PROGRESS. Then the doctor opens the **Consultation** screen (Person 1) to complete it.

**Thread safety:** every change runs inside `synchronized (data) { ... }`, the same lock every
module uses, and the undo history has its own lock (`synchronized (history)`). Events are
published **after** leaving the lock, so listeners (dashboard, autosaver) never run while the lock
is held.

**Screens:**
- `AppointmentsPanel(clinic, doctorId)`: if the logged-in user is a **doctor**, `doctorId` is fixed,
  so they only see their own schedule. Reception passes `null` and sees everyone.
- `QueuePanel(clinic, events)` **subscribes to the EventBus** (Observer), so the queue refreshes
  itself the moment anyone checks in or calls a patient.

**Tests (`ClinicTest`, 28 checks):** normal booking, double booking refused, missing patient, slot
past working hours, unknown department, cancelling a completed appointment refused, priority vs
arrival ordering and switching back, call next on an empty queue, undo of all three commands,
guarded undo, and the proxy refusing a user who isn't logged in (and the data not changing).

---

## 5. Questions you'll likely get (short, confident answers)

- **"Why is your package `hospital.service` and not `hospital.clinic`?"** "That was the name when
  I started the service layer. It holds the clinic service and its patterns. Renaming it is a
  one-line change per file, but I kept it stable so the integration didn't break."
- **"What's the difference between Strategy and Command?"** "Strategy is *how* to do something:
  interchangeable algorithms, here the sort order. Command is *what* to do, as an object: a request
  you can store and undo."
- **"Why is `history` a Deque?"** "I use it as a stack: push on success, pop on undo. Last change
  in, first undone."
- **"What if undo is impossible?"** "The command checks first, returns `Result.fail` with a clear
  reason, and nothing changes."
- **"What if two receptionists book the same slot at the same time?"** "Both calls go through
  `synchronized (data)`, so the second one sees the first booking and is refused as an overlap."
- **"Limitation?"** (Be honest, it sounds senior.) "The undo history is shared by the whole app,
  so if two receptionists work at once, undo reverses the latest change by either of them. A
  per-user history would fix it. Also, undo is one level per change, and there's no redo."
- **"How would you add 'emergency first'?"** "One new class implementing `QueueOrder`, plus one
  dropdown entry. `ClinicManager` doesn't change."
- **"Why does `QueueOrder` have `name()`?"** "So the screen and the event message can show which
  order is active."

---

## 6. The UML (folder `UMls/`)

| Diagram | What to say |
|---|---|
| `Use Case.png` | The 5 actors (Admin, Receptionist, Doctor, Pharmacist, Accountant) and what each can do |
| `1_package_overview.png` | The packages: shared `model`/`ui` in the middle, the 3 feature modules, and `app` on top |
| `Class Diagram.png` | The main classes and their relations |
| **`Class Diagram Strategy.png`** | **Yours**: `QueueOrder` ← `ArrivalOrder` / `PriorityFirstOrder`, used by `ClinicManager` |
| **`Sequence diagram (switching and using the strategy).png`** | **Yours**: dropdown → `setQueueOrder` → `queue()` sorts with the new strategy |
| **`03_appointment_booking_sequence.png`** | **Yours**: Panel → Proxy (permission) → Manager (slot checks) → EventBus |
| **`06_appointment_state.png`** | **Yours**: the BOOKED → CHECKED_IN → IN_PROGRESS → COMPLETED state machine |
| **`07_bonus_command_sequence.png`** | **Yours**: reschedule as a command, `history.push`, then undo with the guarded `alt` branch |
| `Design Patterns.png` | All the patterns on one page (Builder, Decorator, Command, Strategy, Observer, Proxy) |
| `04_consultation_payment_sequence.png` | Person 1 → 3: the doctor completes and prescribes → pharmacy dispenses → billing invoices |
| `05_consultation_activity.png` | The doctor's steps during a visit |
| `5_login_sequence.png`, `3_app_services_main_window.png`, `4_screens_observer.png`, `2_storage_decorator_observer.png` | Person 4: login, main window wiring, screens listening to events, storage with backup |

How to read the sequence diagrams: time goes **down**, solid arrows are calls, dashed arrows are
return values, and an `alt` box means "if / else".

---

## 7. Your teammates, one line each (so you can talk about the whole system)

- **Person 1 (records):** patients, doctors, departments (`RecordsManager`), and the doctor's
  **consultation + prescriptions** (`ConsultationManager`). `ConsultationProxy` also checks that a
  doctor only touches **their own** appointments.
- **Person 3 (pharmacy + billing):** stock and dispensing (`PharmacyManager`), invoices and payments
  (`BillingManager`). **Builder** = `InvoiceBuilder` (fee + medicines + extra services − discount,
  validated in `build()`).
- **Person 4 (app shell):** login with hashed passwords, main window, dashboard, reports, users.
  Storage with the **Decorator** (`BackupDataStore` wraps `FileDataStore`), and `AutoSaver`
  (**Observer**, saves on a background thread).
- **Shared core:** the data classes, `Result`, `EventBus` (**Observer**), `Permissions` (who may do
  what).
- **Wiring:** `HospitalSystem` (**Singleton + Facade**: one database, one event bus, builds all
  managers) and `ScreenFactory` (**Factory**: builds each screen with the user's proxy).

**Your one-liner if they ask "how does your part connect to the others?"**
> "Person 1 creates the patients and doctors I book. When I call a patient, the appointment goes
> IN_PROGRESS, and Person 1's consultation screen completes it. That consultation is what Person 3
> bills. We never call each other directly: we share `HospitalData`, and we tell each other about
> changes through the `EventBus`."
