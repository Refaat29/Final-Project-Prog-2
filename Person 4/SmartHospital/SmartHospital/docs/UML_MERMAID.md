# UML - Person 4 part (Mermaid source)

## Package overview
```mermaid
flowchart LR
    Main --> app
    Main --> records
    Main --> clinic
    Main --> billing
    app --> model
    app --> ui
    records --> model
    clinic --> model
    billing --> model
    records --> ui
    clinic --> ui
    billing --> ui
```

## Storage (Decorator) and autosave (Observer)
```mermaid
classDiagram
    class DataStore {
        <<interface>>
        +load() HospitalData
        +save(HospitalData)
    }
    class FileDataStore
    class BackupDataStore {
        -inner : DataStore
        +usedBackup() boolean
    }
    class AutoSaver {
        +onEvent(HospitalEvent)
        +saveNow()
        +close()
    }
    class HospitalListener {
        <<interface>>
        +onEvent(HospitalEvent)
    }
    class EventBus {
        +subscribe(HospitalListener)
        +publish(type, message)
    }
    DataStore <|.. FileDataStore
    DataStore <|.. BackupDataStore
    BackupDataStore o-- DataStore : wraps
    HospitalListener <|.. AutoSaver
    AutoSaver --> DataStore
    EventBus o-- HospitalListener
```

## Login sequence
```mermaid
sequenceDiagram
    actor U as User
    participant L as LoginFrame
    participant A as AuthService
    participant M as Main
    participant F as MainFrame
    U->>L: username + password
    L->>A: login(username, password)
    alt wrong username, wrong password or inactive
        A-->>L: Result.fail("Wrong username or password")
        L-->>U: show message
    else accepted
        A-->>L: Result.ok(User)
        L->>M: onLogin(user)
        M->>M: wrap each service in its proxy for this user
        M->>F: new MainFrame(user, services, events)
        F-->>U: sidebar with the screens of the user's role
    end
```
