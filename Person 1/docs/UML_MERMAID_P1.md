# Person 1 diagrams

## Use case diagram

```mermaid
flowchart LR
    Admin([Administrator])
    Rec([Receptionist])
    Doc([Doctor])
    Ph([Pharmacist])
    Acc([Accountant])

    subgraph SYS[Smart Hospital System]
        direction TB
        UC1([Login])
        UC2([Manage patients])
        UC3([Search patient directory])
        UC4([Manage doctors and departments])
        UC5([Book / reschedule / cancel appointment])
        UC6([Check in patient and manage queue])
        UC7([Call next patient])
        UC8([View patient history])
        UC9([Record consultation])
        UC10([Prescribe medication])
        UC11([Dispense or reject prescription])
        UC12([Manage medication stock])
        UC13([Create invoice and record payment])
        UC14([View dashboard and reports])
        UC15([Manage user accounts])
    end

    Admin --- UC1
    Admin --- UC2
    Admin --- UC3
    Admin --- UC4
    Admin --- UC5
    Admin --- UC6
    Admin --- UC12
    Admin --- UC13
    Admin --- UC14
    Admin --- UC15

    Rec --- UC1
    Rec --- UC2
    Rec --- UC3
    Rec --- UC5
    Rec --- UC6
    Rec --- UC7

    Doc --- UC1
    Doc --- UC7
    Doc --- UC8
    Doc --- UC9
    Doc --- UC10

    Ph --- UC1
    Ph --- UC11
    Ph --- UC12

    Acc --- UC1
    Acc --- UC13
    Acc --- UC14
```

## Class diagram (model + records)

```mermaid
classDiagram
    direction TB

    class Role {
        <<enumeration>>
        ADMIN
        RECEPTIONIST
        DOCTOR
        PHARMACIST
        ACCOUNTANT
    }
    class Action {
        <<enumeration>>
        MANAGE_PATIENTS
        MANAGE_DOCTORS
        VIEW_RECORDS
        CONSULT
        MANAGE_APPOINTMENTS
        CALL_PATIENTS
        DISPENSE
        MANAGE_STOCK
        BILL
        VIEW_REPORTS
        MANAGE_USERS
    }
    class AppointmentStatus {
        <<enumeration>>
        BOOKED
        CHECKED_IN
        IN_PROGRESS
        COMPLETED
        CANCELLED
        NO_SHOW
        +canMoveTo(next) boolean
    }

    class Patient {
        -String id
        -String name
        -String phone
        -String address
        -LocalDate dateOfBirth
        -String emergencyContact
        -boolean active
    }
    class Doctor {
        -String id
        -String name
        -String department
        -String specialty
        -LocalTime startTime
        -LocalTime endTime
        -int slotMinutes
        -double fee
        -boolean active
    }
    class User {
        -String username
        -String passwordHash
        -String fullName
        -Role role
        -String doctorId
        -boolean active
    }
    class Appointment {
        -String id
        -String patientId
        -String doctorId
        -LocalDateTime start
        -AppointmentStatus status
        -int token
        -boolean priority
    }
    class Consultation {
        -String id
        -String appointmentId
        -String patientId
        -String doctorId
        -String symptoms
        -String vitals
        -String diagnosis
        -String notes
        -String tests
        -LocalDateTime time
    }
    class Prescription {
        -String id
        -String consultationId
        -String patientId
        -String medicationId
        -int quantity
        -int dispensed
        +remaining() int
    }
    class Medication {
        -String id
        -String name
        -int quantity
        -int reorderLevel
        -double unitPrice
        +isLowStock() boolean
    }
    class Invoice {
        -String id
        -String consultationId
        -String patientId
        +total() double
        +balance() double
    }

    class HospitalData {
        +List patients
        +List doctors
        +List departments
        +List appointments
        +List consultations
        +List prescriptions
        +List medications
        +List invoices
        +nextId(prefix) String
    }
    class Result~T~ {
        -T value
        -String error
        +ok(value) Result
        +fail(why) Result
        +isOk() boolean
    }
    class EventBus {
        +subscribe(listener)
        +publish(type, message)
    }
    class Permissions {
        +allowed(user, action) boolean$
    }

    class RecordsService {
        <<interface>>
        +addPatient(...) Result~Patient~
        +updatePatient(...) Result~Void~
        +setPatientActive(id, active) Result~Void~
        +searchPatients(text, activeOnly) List
        +patient(id) Patient
        +appointmentsOf(patientId) List
        +invoicesOf(patientId) List
        +visitsOf(patientId) List
        +addDoctor(...) Result~Doctor~
        +updateDoctor(...) Result~Void~
        +setDoctorActive(id, active) Result~Void~
        +doctors(activeOnly) List
        +doctorsIn(department) List
        +addDepartment(name) Result~Void~
        +departments() List
    }
    class ConsultationService {
        <<interface>>
        +history(patientId) List
        +prescriptionsOf(patientId) List
        +complete(appointmentId, ...) Result~Consultation~
        +prescribe(consultationId, ...) Result~Prescription~
        +medications() List
        +inProgressOf(doctorId) Appointment
        +patient(id) Patient
        +appointment(id) Appointment
        +consultation(id) Consultation
    }
    class RecordsManager {
        -HospitalData data
        -EventBus events
    }
    class ConsultationManager {
        -HospitalData data
        -EventBus events
    }
    class RecordsProxy {
        -RecordsService real
        -User user
    }
    class ConsultationProxy {
        -ConsultationService real
        -User user
        -isMine(recordDoctorId) boolean
    }
    class PatientsPanel
    class DoctorsPanel
    class ConsultationPanel

    RecordsService <|.. RecordsManager
    RecordsService <|.. RecordsProxy
    ConsultationService <|.. ConsultationManager
    ConsultationService <|.. ConsultationProxy

    RecordsProxy o--> RecordsService : delegates to
    ConsultationProxy o--> ConsultationService : delegates to
    RecordsProxy ..> Permissions : checks
    ConsultationProxy ..> Permissions : checks
    RecordsProxy --> User
    ConsultationProxy --> User

    RecordsManager --> HospitalData
    RecordsManager --> EventBus
    ConsultationManager --> HospitalData
    ConsultationManager --> EventBus

    PatientsPanel --> RecordsService
    DoctorsPanel --> RecordsService
    ConsultationPanel --> ConsultationService

    User --> Role
    Permissions ..> Action
    Appointment --> AppointmentStatus
    Appointment "*" --> "1" Patient
    Appointment "*" --> "1" Doctor
    Consultation "1" --> "1" Appointment
    Prescription "*" --> "1" Consultation
    Prescription "*" --> "1" Medication
    Invoice "*" --> "1" Consultation
    HospitalData o-- Patient
    HospitalData o-- Doctor
    HospitalData o-- Appointment
    HospitalData o-- Consultation
    HospitalData o-- Prescription
    HospitalData o-- Medication
    HospitalData o-- Invoice
```

## Sequence diagram: consultation

```mermaid
sequenceDiagram
    actor Dr as Doctor
    participant UI as ConsultationPanel
    participant PX as ConsultationProxy
    participant PM as Permissions
    participant CM as ConsultationManager
    participant HD as HospitalData
    participant EB as EventBus
    participant AS as AutoSaver

    Dr->>UI: Fill symptoms, vitals, diagnosis and press Complete visit
    UI->>PX: complete(appointmentId, symptoms, vitals, diagnosis, notes, tests)
    PX->>PM: allowed(user, CONSULT)
    PM-->>PX: true or false

    alt role not allowed
        PX-->>UI: Result.fail("You are not allowed to complete a consultation")
        UI-->>Dr: Error dialog
    else role allowed
        PX->>CM: appointment(appointmentId)
        CM-->>PX: Appointment or null

        alt appointment not found
            PX-->>UI: Result.fail("Appointment not found")
            UI-->>Dr: Error dialog
        else belongs to another doctor
            PX-->>UI: Result.fail("You are not allowed to complete another doctor's appointment")
            UI-->>Dr: Error dialog
        else belongs to this doctor
            PX->>CM: complete(...)
            CM->>HD: synchronized(data) findAppointment(id)
            HD-->>CM: Appointment
            CM->>CM: status.canMoveTo(COMPLETED)? symptoms and diagnosis present?

            alt validation fails
                CM-->>PX: Result.fail(reason)
                PX-->>UI: Result.fail(reason)
                UI-->>Dr: Error dialog, nothing changed
            else valid
                CM->>HD: nextId("C"), add Consultation
                CM->>HD: appointment.setStatus(COMPLETED)
                CM->>EB: publish("CONSULTATION", message)
                EB->>AS: onEvent(event)
                AS->>AS: save on background thread
                CM-->>PX: Result.ok(consultation)
                PX-->>UI: Result.ok(consultation)

                loop each prescription in the list
                    UI->>PX: prescribe(consultationId, medicationId, dosage, ...)
                    PX->>CM: consultation(consultationId)
                    CM-->>PX: Consultation (owner check passes)
                    PX->>CM: prescribe(...)
                    CM->>HD: add Prescription
                    CM->>EB: publish("CONSULTATION", message)
                    CM-->>UI: Result.ok(prescription)
                end

                UI-->>Dr: Visit completed
            end
        end
    end
```