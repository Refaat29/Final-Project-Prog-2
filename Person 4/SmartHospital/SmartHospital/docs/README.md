# Smart Hospital Management System

Java 17+ and Swing. Programming II final project.

## Run
1. Install JDK 17 or newer.
2. Double-click `run.bat` (builds, then starts the app). `test.bat` builds and runs all tests.
3. The data is saved next to the app in `hospital.dat` (the previous save is kept in `hospital.bak`).

## First-run accounts
| Username | Password | Role |
|---|---|---|
| admin | admin123 | Administrator |
| reception | reception123 | Receptionist |
| pharmacy | pharmacy123 | Pharmacist |
| accounts | accounts123 | Accountant |

Doctor accounts: log in as admin, open **Users**, add a user with role DOCTOR and an existing doctor id.
Change these passwords after the first login.

## Packages
- `hospital.model`: data classes, `Result`, `EventBus`, `Permissions`
- `hospital.ui`: `Theme`, `ListTableModel`
- `hospital.records`, `hospital.clinic`, `hospital.billing`: the three feature modules
- `hospital.app`: login, storage, dashboard, reports, users, main window

## Patterns
Builder (invoices), Proxy (permissions), Decorator (`BackupDataStore`), Strategy (queue order), Observer (`EventBus`).

## Limitations
Passwords are hashed with plain SHA-256 (no salt). Data is one file, so one app instance at a time.
