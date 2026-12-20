# Smart Hospital Management System

Java 17+ and Swing. Programming II final project. One app built from five folders: one per
team member plus a shared core everyone builds on.

## Build, run, test (from this folder)

Windows:
```
build.bat run
build.bat test
```

Linux / macOS:
```
./build.sh run
./build.sh test
```

`build` compiles every folder below into `out/`. `test` runs all four test suites
(`RecordsTest`, `ClinicTest`, `BillingTest`, `AppTest`) through `hospital.AllTests`.
Data is saved to `hospital.dat` (previous save kept in `hospital.bak`) in the folder you run from.

First-run accounts: `admin/admin123`, `reception/reception123`, `pharmacy/pharmacy123`,
`accounts/accounts123`. Doctor logins: as admin, add a doctor in **Doctors**, then add a user
with role DOCTOR and that doctor's id in **Users**.

## Folders

| Folder | Package | What it does |
|---|---|---|
| `Shared core/` | `hospital.model`, `hospital.ui` | Data classes, `Result`, `EventBus`, `Permissions`, `Theme`. Everyone compiles against this one copy. |
| `Person 1/` | `hospital.records` | Patients, doctors, departments, consultations and prescriptions |
| `Person 2/` | `hospital.service` | Appointments, booking, undo, check-in queue |
| `Person 3/` | `hospital.billing` | Pharmacy stock, dispensing, invoices, payments |
| `Person 4/SmartHospital/SmartHospital/` | `hospital.app`, `hospital.Main` | Login, storage, autosave, dashboard, reports, users, main window, and the wiring of all modules |
| `UMls/` | | UML diagrams |

How the modules are connected (all in `Person 4/.../src/hospital/`):
- `app/HospitalSystem.java` (Singleton + Facade) creates the one `HospitalData`, `EventBus`, storage,
  autosave and the five managers.
- `app/gui/ScreenFactory.java` (Factory) builds each screen for the logged-in user, with its service
  wrapped in the permission proxy.
- `Main.java` just gets the system, shows the login, and opens `MainFrame` with the factory's screens.

Not part of the build (kept as each person's working copies): `Person 2/model/` (an older draft of
three shared classes) and `Person 4/.../src/hospital/model` + `ui` (Person 4's copy of the shared
core). The build always uses `Shared core/`.

## Design patterns

Proxy (permissions per module), Builder (`InvoiceBuilder`), Strategy (`QueueOrder`: arrival vs
priority first), Command (`AppointmentCommand`: book / cancel / reschedule with undo),
Observer (`EventBus`), Decorator (`BackupDataStore` around `FileDataStore`),
Singleton and Facade (`HospitalSystem`), Factory (`ScreenFactory`).
