# Yurt Yönetim Sistemi - Yazılım Mimarisi Belgesi

Bu belge sistemin mimarisini, kullanılan tasarım desenlerini ve temel akışları diyagramlarla açıklar.
Diyagramlar [Mermaid](https://mermaid.js.org) ile yazılmıştır: GitHub'da ve IntelliJ'in Markdown
önizlemesinde doğrudan çizilir. Rapora eklemek için `docs/diyagramlar.html` dosyasını tarayıcıda açıp
yazdırabilir (PDF) veya diyagramların ekran görüntüsünü alabilirsiniz.

**İçindekiler**

1. [Mimari genel bakış (katmanlı mimari)](#1-mimari-genel-bakış-katmanlı-mimari)
2. [Paketler ve sorumlulukları](#2-paketler-ve-sorumlulukları)
3. [Alan modeli - sınıf diyagramı](#3-alan-modeli---sınıf-diyagramı)
4. [Tasarım desenleri](#4-tasarım-desenleri)
5. [Akış (sequence) diyagramları](#5-akış-sequence-diyagramları)
6. [Veritabanı - ER diyagramı](#6-veritabanı---er-diyagramı)
7. [Önemli mimari kararlar](#7-önemli-mimari-kararlar)

---

## 1. Mimari genel bakış (katmanlı mimari)

Sistem **katmanlı mimari** (layered architecture) ile tasarlanmıştır. Her katman yalnızca bir alttaki
katmanı kullanır:

- **Sunum katmanı** ekranları gösterir ve kullanıcı olaylarını servislere iletir. İş kuralı içermez.
  Bu katman kendi içinde **MVC** yapısındadır: görünüm (FXML + CSS), denetleyici (Controller), model (`com.yurt.model`).
- **İş katmanı** (servisler) tüm iş kurallarını, yetki kontrollerini ve transaction sınırlarını yönetir.
- **Veri erişim katmanı** (DAO) SQL sorgularını çalıştırır ve sonuçları model nesnelerine dönüştürür.

Sunum katmanındaki hiçbir sınıf DAO'ya doğrudan erişmez; kurallar bu sayede tek bir yerde (servislerde) toplanır
ve hem arayüzden hem testlerden aynı şekilde uygulanır.

```mermaid
flowchart TB
    user(["👤 Kullanıcı<br/>(Personel / Öğrenci)"])

    subgraph UI["Sunum katmanı - com.yurt.ui"]
        direction LR
        fxml["FXML görünümleri<br/>+ styles.css"]
        ctrl["Controller sınıfları<br/>LoginController, RoomsController,<br/>StaffLeaveController, ..."]
        fxml --- ctrl
    end

    subgraph SVC["İş katmanı - com.yurt.service"]
        direction LR
        svc["AuthService · DormitoryService · RoomService<br/>StudentService · PlacementService<br/>LeaveRequestService · NotificationService · DashboardService"]
        auth["Authorization<br/>(rol kontrolü)"]
    end

    subgraph DAO["Veri erişim katmanı - com.yurt.dao"]
        direction LR
        base["BaseDao#lt;T#gt;"]
        daos["UserDao · DormitoryDao · RoomDao<br/>PlacementDao · LeaveRequestDao · NotificationDao"]
        tx["TransactionManager"]
        daos --> base
    end

    db[("MySQL<br/>yurt_db")]

    subgraph CROSS["Ortak paketler"]
        direction LR
        model["model / model.state<br/>(varlıklar, State)"]
        obs["observer<br/>(bildirimler)"]
        sec["security<br/>(Session, BCrypt)"]
        fac["factory<br/>(UserFactory)"]
        cfg["config<br/>(DatabaseConnection)"]
    end

    user --> UI
    ctrl -->|"çağırır<br/>(arka plan iş parçacığında)"| svc
    svc --> daos
    svc --> tx
    base -->|"JDBC"| cfg
    cfg --> db
    svc -.-> obs
    svc -.-> sec
    daos -.-> fac
```

---

## 2. Paketler ve sorumlulukları

| Paket | Sorumluluk | Önemli sınıflar |
|---|---|---|
| `com.yurt.app` | Uygulamanın başlatılması | `Launcher`, `YurtApp` |
| `com.yurt.config` | Veritabanı bağlantısı (Singleton) | `DatabaseConnection` |
| `com.yurt.model` | Varlık sınıfları ve sabit değer listeleri (enum) | `User`, `Student`, `Staff`, `Dormitory`, `Room`, `Placement`, `LeaveRequest`, `Notification` |
| `com.yurt.model.state` | İzin talebi durumları (State) | `LeaveRequestState`, `PendingState`, `ApprovedState`, `RejectedState`, `CancelledState` |
| `com.yurt.dao` | SQL sorguları, transaction yönetimi (Template Method) | `BaseDao<T>`, `*Dao`, `TransactionManager` |
| `com.yurt.service` | İş kuralları, yetki kontrolü | `*Service`, `Authorization`, `BusinessRuleException` |
| `com.yurt.factory` | Rol bilgisine göre kullanıcı nesnesi üretimi (Factory) | `UserFactory` |
| `com.yurt.observer` | İzin talebi olaylarının dinlenmesi (Observer) | `LeaveRequestSubject`, `LeaveRequestObserver`, `NotificationObserver`, `LoggingObserver` |
| `com.yurt.security` | Oturum (Singleton) ve şifre hash'leme | `Session`, `PasswordHasher` |
| `com.yurt.ui` | JavaFX ekranları ve yardımcıları | `SceneNavigator`, `HomeController`, `*Controller`, `UiTasks`, `FormDialog` |

---

## 3. Alan modeli - sınıf diyagramı

`User` soyut bir sınıftır; `Student` ve `Staff` ondan türer. Veritabanında da aynı yapı vardır: ortak alanlar
`users` tablosunda, role özgü alanlar `students` / `staff` tablolarındadır.

```mermaid
classDiagram
    direction LR

    class User {
        <<abstract>>
        -Integer id
        -String username
        -String passwordHash
        -String firstName
        -String lastName
        -String email
        -String phone
        -boolean active
        +getRole()* Role
        +getFullName() String
    }
    class Student {
        -String studentNo
        -String department
        -int classYear
        -Gender gender
        -LocalDate birthDate
    }
    class Staff {
        -String employeeNo
        -String title
        -Integer dormitoryId
    }
    class Dormitory {
        -Integer id
        -String name
        -DormitoryGender gender
        -String address
        -int floorCount
    }
    class Room {
        -Integer id
        -String roomNumber
        -int floor
        -int capacity
        -RoomStatus status
        -int occupancy
        +getFreeBeds() int
        +isFull() boolean
        +getLabel() String
    }
    class Placement {
        -Integer id
        -LocalDate startDate
        -LocalDate endDate
        -PlacementStatus status
        +isActive() boolean
    }
    class LeaveRequest {
        -Integer id
        -LocalDate startDate
        -LocalDate endDate
        -String destination
        -String reason
        -LeaveStatus status
        -String reviewNote
        +getState() LeaveRequestState
        +approve(staffId, note)
        +reject(staffId, note)
        +cancel()
        +getDayCount() long
    }
    class Notification {
        -Integer id
        -String title
        -String message
        -boolean read
    }
    class DormitoryGender {
        <<enumeration>>
        FEMALE
        MALE
        MIXED
        +accepts(Gender) boolean
    }
    class RoomStatus {
        <<enumeration>>
        AVAILABLE
        MAINTENANCE
        CLOSED
    }
    class LeaveStatus {
        <<enumeration>>
        PENDING
        APPROVED
        REJECTED
        CANCELLED
    }

    User <|-- Student
    User <|-- Staff
    Dormitory "1" *-- "0..*" Room : içerir
    Room "1" o-- "0..*" Placement : yerleşimler
    Student "1" -- "0..*" Placement : kalır
    Student "1" -- "0..*" LeaveRequest : oluşturur
    Staff "0..1" -- "0..*" LeaveRequest : değerlendirir
    User "1" -- "0..*" Notification : alır
    Dormitory ..> DormitoryGender
    Room ..> RoomStatus
    LeaveRequest ..> LeaveStatus
```

**Kurallar (iş katmanında ve veritabanında korunur):**

- Bir öğrencinin aynı anda en fazla **bir aktif yerleşimi** olabilir.
- Bir odadaki aktif yerleşim sayısı **kapasiteyi aşamaz**; yalnızca **Müsait** odalara yerleştirme yapılır.
- Öğrenci yalnızca **cinsiyetine uygun** binaya yerleştirilir (`DormitoryGender.accepts`).
- İzin talebi en fazla 30 gün sürebilir, geçmiş bir tarihte başlayamaz ve aynı öğrencinin başka bir talebiyle çakışamaz.

---

## 4. Tasarım desenleri

| Desen | Tür | Nerede | Çözdüğü problem |
|---|---|---|---|
| **Singleton** | Yaratımsal | `DatabaseConnection`, `Session` | Uygulama boyunca tek bağlantı ve tek oturum bilgisi |
| **Factory** | Yaratımsal | `UserFactory` | Rol bilgisine göre doğru kullanıcı sınıfını üretmek |
| **Template Method** | Davranışsal | `BaseDao<T>` | JDBC işlemlerindeki tekrarlanan kodu tek yerde toplamak |
| **State** | Davranışsal | `model.state` | İzin talebinin durumuna göre değişen davranışları yönetmek |
| **Observer** | Davranışsal | `observer` + `LeaveRequestService` | Talep değişince bildirim/log gibi işleri servisten ayırmak |
| *Katmanlı mimari, MVC, DAO* | Mimari | Tüm proje | Sorumlulukların katmanlara ayrılması |

### 4.1 Singleton

**Problem:** Uygulamanın her yerinden aynı veritabanı bağlantısına ve aynı oturum bilgisine erişilmesi gerekir.
Birden fazla örnek olursa bağlantılar gereksiz yere çoğalır ve transaction'lar farklı bağlantılara dağılır.

**Çözüm:** Yapıcı metot `private`; tek örneğe `getInstance()` ile erişilir.

- `DatabaseConnection`: **çift kontrollü kilitleme** (double-checked locking) + `volatile` alan ile thread-safe tembel oluşturma.
- `Session`: **holder sınıfı** yöntemi (JVM'in sınıf yükleme garantisiyle thread-safe).

```mermaid
classDiagram
    class DatabaseConnection {
        <<Singleton>>
        -DatabaseConnection instance$
        -String url
        -String username
        -String password
        -Connection connection
        -DatabaseConnection()
        +getInstance()$ DatabaseConnection
        +getConnection() Connection
        +close()
    }
    class Session {
        <<Singleton>>
        -User currentUser
        -LocalDateTime loginTime
        -Session()
        +getInstance()$ Session
        +login(User)
        +logout()
        +requireUser() User
        +hasRole(Role) boolean
    }
    note for DatabaseConnection "Çift kontrollü kilitleme:<br>if (instance == null)<br>  synchronized (...)<br>    if (instance == null) instance = new ..."
    BaseDao ..> DatabaseConnection : getConnection()
    TransactionManager ..> DatabaseConnection
    AuthService ..> Session : login / logout
    Authorization ..> Session : requireUser()
```

### 4.2 Factory

**Problem:** Veritabanından okunan kullanıcının rolü (`STUDENT` / `STAFF`) çalışma anında belli olur. Hangi
sınıfın oluşturulacağına karar veren `if/else` bloklarının kodun her yerine dağılması istenmez.

**Çözüm:** Nesne üretimi `UserFactory`'de toplanır. Yeni bir rol eklendiğinde yalnızca `Role` ve `UserFactory` değişir.

```mermaid
classDiagram
    class UserFactory {
        <<Factory>>
        +create(Role)$ User
        +create(String roleCode)$ User
    }
    class User {
        <<abstract>>
        +getRole()* Role
    }
    class Student
    class Staff
    User <|-- Student
    User <|-- Staff
    UserFactory ..> Student : STUDENT
    UserFactory ..> Staff : STAFF
    UserDao ..> UserFactory : mapRow() - rol sütununa göre
    StudentService ..> UserFactory : yeni öğrenci kaydı
```

### 4.3 Template Method

**Problem:** Her DAO'da bağlantı alma, `PreparedStatement` hazırlama, parametre bağlama, sonuçları dolaşma,
kaynakları kapatma ve hataları çevirme adımları aynıdır; değişen tek şey **bir satırın nesneye nasıl dönüştürüleceğidir**.

**Çözüm:** `BaseDao<T>` algoritmanın iskeletini (`queryList`, `queryOne`, `executeUpdate`, ...) tanımlar;
alt sınıflar yalnızca soyut `mapRow()` adımını (ve CRUD metotlarını) doldurur.

```mermaid
classDiagram
    class BaseDao~T~ {
        <<abstract>>
        +findById(int)* Optional~T~
        +findAll()* List~T~
        +insert(T)* T
        +update(T)* boolean
        +deleteById(int)* boolean
        #mapRow(ResultSet)* T
        #queryList(sql, params) List~T~
        #queryOne(sql, params) Optional~T~
        #executeUpdate(sql, params) int
        #executeInsert(sql, params) int
        #queryInt(sql, params) int
        #bindParams(PreparedStatement, params)
    }
    class UserDao {
        #mapRow(ResultSet) User
        +findByUsername(String)
    }
    class RoomDao {
        #mapRow(ResultSet) Room
        +findByIdForUpdate(int)
    }
    class PlacementDao {
        #mapRow(ResultSet) Placement
        +findActiveByStudent(int)
    }
    class LeaveRequestDao {
        #mapRow(ResultSet) LeaveRequest
        +countOverlapping(...)
    }
    class DormitoryDao {
        #mapRow(ResultSet) Dormitory
    }
    class NotificationDao {
        #mapRow(ResultSet) Notification
    }
    BaseDao <|-- UserDao
    BaseDao <|-- RoomDao
    BaseDao <|-- PlacementDao
    BaseDao <|-- LeaveRequestDao
    BaseDao <|-- DormitoryDao
    BaseDao <|-- NotificationDao
    note for BaseDao "Şablon metot (queryList):<br>1. bağlantıyı al<br>2. sorguyu hazırla, parametreleri bağla<br>3. her satır için mapRow(rs)  ← alt sınıf<br>4. kaynakları kapat<br>5. SQLException → DaoException"
```

### 4.4 State

**Problem:** Bir izin talebine hangi işlemin yapılabileceği durumuna bağlıdır. Örneğin bekleyen talep onaylanabilir,
reddedilmiş talep onaylanamaz, onaylı talep ise yalnızca henüz başlamadıysa iptal edilebilir. Bu kurallar
`if (status == ...)` bloklarıyla yazılsaydı her yeni durum veya işlem tüm blokların değişmesini gerektirirdi.

**Çözüm:** Her durum ayrı bir sınıftır. `LeaveRequest`, işlemleri o anki durum nesnesine devreder.
Arayüzdeki `default` metotlar varsayılan olarak geçişi reddeder (`InvalidStateTransitionException`);
her durum yalnızca izin verdiği geçişleri yeniden tanımlar (override eder).

```mermaid
classDiagram
    class LeaveRequest {
        -LeaveStatus status
        +getState() LeaveRequestState
        +approve(staffId, note)
        +reject(staffId, note)
        +cancel()
        +canApprove() boolean
        +canCancel() boolean
    }
    class LeaveRequestState {
        <<interface>>
        +getStatus() LeaveStatus
        +approve(request, staffId, note)
        +reject(request, staffId, note)
        +cancel(request)
        +canApprove(request) boolean
        +canReject(request) boolean
        +canCancel(request) boolean
        +of(LeaveStatus)$ LeaveRequestState
    }
    class PendingState {
        +approve() ✔
        +reject() ✔
        +cancel() ✔
    }
    class ApprovedState {
        +cancel() ✔ (başlamadıysa)
    }
    class RejectedState {
        son durum
    }
    class CancelledState {
        son durum
    }
    class InvalidStateTransitionException
    LeaveRequest --> LeaveRequestState : işlemleri devreder
    LeaveRequestState <|.. PendingState
    LeaveRequestState <|.. ApprovedState
    LeaveRequestState <|.. RejectedState
    LeaveRequestState <|.. CancelledState
    LeaveRequestState ..> InvalidStateTransitionException : geçersiz geçişte
```

**Durum geçişleri:**

```mermaid
stateDiagram-v2
    direction LR
    state "Beklemede" as PENDING
    state "Onaylandı" as APPROVED
    state "Reddedildi" as REJECTED
    state "İptal Edildi" as CANCELLED

    [*] --> PENDING : öğrenci talep oluşturur
    PENDING --> APPROVED : personel onaylar
    PENDING --> REJECTED : personel reddeder<br/>(gerekçe zorunlu)
    PENDING --> CANCELLED : öğrenci iptal eder
    APPROVED --> CANCELLED : öğrenci iptal eder<br/>[izin henüz başlamadıysa]
    APPROVED --> [*]
    REJECTED --> [*]
    CANCELLED --> [*]
```

### 4.5 Observer

**Problem:** Bir izin talebi oluşturulduğunda veya karara bağlandığında ilgili kişilere bildirim gitmeli ve olay
kaydedilmelidir. Bu işler doğrudan `LeaveRequestService` içine yazılırsa servis bildirim ve log ayrıntılarına
bağımlı hale gelir; yeni bir tepki (ör. e-posta) eklemek servisi değiştirmeyi gerektirir.

**Çözüm:** `LeaveRequestService` bir **konu** (subject) olarak gözlemci listesini tutar ve her olayda
`notifyObservers()` çağırır. Yeni bir tepki eklemek için yalnızca yeni bir `LeaveRequestObserver` yazıp
`attach()` ile eklemek yeterlidir; servis kodu değişmez (açık/kapalı ilkesi).

| Olay | `NotificationObserver` tepkisi |
|---|---|
| `CREATED` | Tüm aktif personele "yeni izin talebi" bildirimi |
| `APPROVED` / `REJECTED` | Öğrenciye karar bildirimi (personelin notuyla) |
| `CANCELLED` | Tüm aktif personele "talep iptal edildi" bildirimi |

```mermaid
classDiagram
    class LeaveRequestSubject {
        <<interface>>
        +attach(LeaveRequestObserver)
        +detach(LeaveRequestObserver)
        +notifyObservers(LeaveRequestEvent)
    }
    class LeaveRequestObserver {
        <<interface>>
        +onLeaveRequestEvent(LeaveRequestEvent)
    }
    class LeaveRequestService {
        -List~LeaveRequestObserver~ observers
        +createDefault()$ LeaveRequestService
        +createRequest(...) LeaveRequest
        +approve(id, note) LeaveRequest
        +reject(id, note) LeaveRequest
        +cancel(id) LeaveRequest
    }
    class LeaveRequestEvent {
        <<record>>
        +Type type
        +LeaveRequest request
    }
    class NotificationObserver {
        -NotificationDao notificationDao
        -UserDao userDao
        +onLeaveRequestEvent(event)
    }
    class LoggingObserver {
        +onLeaveRequestEvent(event)
    }
    LeaveRequestSubject <|.. LeaveRequestService
    LeaveRequestObserver <|.. NotificationObserver
    LeaveRequestObserver <|.. LoggingObserver
    LeaveRequestService o-- "0..*" LeaveRequestObserver : observers
    LeaveRequestService ..> LeaveRequestEvent : oluşturur
    NotificationObserver ..> NotificationDao : bildirim kaydeder
```

> Gözlemciler talep işlemiyle **aynı transaction** içinde çalışır. Bildirim kaydedilemezse talep işlemi de geri
> alınır; böylece "talep onaylandı ama öğrenciye haber gitmedi" gibi tutarsız bir durum oluşmaz.

---

## 5. Akış (sequence) diyagramları

### 5.1 Giriş

```mermaid
sequenceDiagram
    autonumber
    actor K as Kullanıcı
    participant LC as LoginController
    participant AS as AuthService
    participant UD as UserDao
    participant UF as UserFactory
    participant PH as PasswordHasher
    participant S as Session
    participant SN as SceneNavigator

    K->>LC: kullanıcı adı + şifre, "Giriş Yap"
    LC->>AS: login(username, password)
    Note right of LC: arka plan iş parçacığında (Task)
    AS->>UD: findByUsername(username)
    UD->>UF: create(rs.role)
    UF-->>UD: Student / Staff
    UD-->>AS: Optional#lt;User#gt;
    AS->>PH: verify(password, passwordHash)
    alt şifre yanlış veya kullanıcı yok
        AS-->>LC: AuthenticationException("Kullanıcı adı veya şifre hatalı.")
        LC-->>K: hata mesajı
    else hesap pasif
        AS-->>LC: AuthenticationException("Hesabınız pasif ...")
    else başarılı
        AS->>S: login(user)
        AS-->>LC: user
        LC->>SN: showHomeFor(user)
        SN-->>K: rolüne göre personel / öğrenci ana ekranı
    end
```

### 5.2 İzin talebinin onaylanması (State + Observer + Transaction)

```mermaid
sequenceDiagram
    autonumber
    actor P as Personel
    participant C as StaffLeaveController
    participant LS as LeaveRequestService
    participant TM as TransactionManager
    participant LD as LeaveRequestDao
    participant LR as LeaveRequest
    participant ST as PendingState
    participant NO as NotificationObserver
    participant ND as NotificationDao

    P->>C: talebi seç, "Onayla"
    C->>LS: approve(id, note)
    LS->>LS: Authorization.requireStaff()
    LS->>TM: inTransaction(...)
    Note right of TM: autoCommit = false
    rect rgb(238, 243, 250)
        LS->>LD: findByIdForUpdate(id)
        Note right of LD: SELECT ... FOR UPDATE<br/>(satır kilitlenir)
        LD-->>LS: LeaveRequest
        LS->>LR: approve(staffId, note)
        LR->>ST: approve(this, staffId, note)
        Note right of LR: State: işlem o anki<br/>durum nesnesine devredilir
        alt durum Beklemede değil
            LR-->>LS: InvalidStateTransitionException
            TM-->>LS: ROLLBACK
        else Beklemede
            ST->>LR: status = APPROVED,<br/>reviewedBy, reviewedAt
            LS->>LD: update(request)
            LS->>NO: notifyObservers(APPROVED)
            Note right of LS: Observer
            NO->>ND: insert(öğrenciye bildirim)
            TM-->>LS: COMMIT
        end
    end
    LS-->>C: güncel talep
    C-->>P: liste yenilenir
```

### 5.3 Öğrencinin başka odaya taşınması

```mermaid
sequenceDiagram
    autonumber
    actor P as Personel
    participant C as PlacementController
    participant PS as PlacementService
    participant PD as PlacementDao
    participant RD as RoomDao
    participant ND as NotificationDao

    P->>C: yerleşimi seç, "Başka Odaya Taşı", yeni oda
    C->>PS: transferStudent(placementId, newRoomId)
    PS->>PS: Authorization.requireStaff()
    Note over PS: TransactionManager.inTransaction - başlangıç
    PS->>PD: findByIdForUpdate(placementId)
    PS->>RD: findByIdForUpdate(newRoomId)
    Note right of RD: hedef oda kilitlenir:<br/>aynı anda iki kişi son yatağı alamaz
    PS->>PS: kontroller: oda Müsait mi?<br/>cinsiyet uygun mu? boş yatak var mı?
    alt kural ihlali
        PS-->>C: BusinessRuleException → ROLLBACK
    else
        PS->>PD: end(placementId, bugün)
        PS->>PD: insert(yeni yerleşim, bugün)
        PS->>ND: insert("Odanız değiştirildi")
        Note over PS: COMMIT
        PS-->>C: yeni yerleşim
    end
```

---

## 6. Veritabanı - ER diyagramı

```mermaid
erDiagram
    users ||--o| students : "öğrenci ise"
    users ||--o| staff : "personel ise"
    dormitories ||--o{ rooms : "içerir"
    dormitories |o--o{ staff : "sorumlu"
    rooms ||--o{ placements : ""
    students ||--o{ placements : ""
    staff |o--o{ placements : "yerleştiren"
    students ||--o{ leave_requests : ""
    staff |o--o{ leave_requests : "değerlendiren"
    users ||--o{ notifications : ""

    users {
        int id PK
        varchar username UK
        char password_hash "BCrypt (60)"
        enum role "STUDENT | STAFF"
        varchar first_name
        varchar last_name
        varchar email UK
        varchar phone
        boolean is_active
        timestamp created_at
    }
    students {
        int user_id PK, FK
        varchar student_no UK
        varchar department
        tinyint class_year
        enum gender "FEMALE | MALE"
        date birth_date
    }
    staff {
        int user_id PK, FK
        varchar employee_no UK
        varchar title
        int dormitory_id FK
    }
    dormitories {
        int id PK
        varchar name UK
        enum gender "FEMALE | MALE | MIXED"
        varchar address
        tinyint floor_count
    }
    rooms {
        int id PK
        int dormitory_id FK "UK (dormitory_id, room_number)"
        varchar room_number
        tinyint floor
        tinyint capacity
        enum status "AVAILABLE | MAINTENANCE | CLOSED"
    }
    placements {
        int id PK
        int student_id FK
        int room_id FK
        date start_date
        date end_date
        enum status "ACTIVE | ENDED"
        int created_by FK
        int active_student_id UK "üretilmiş sütun"
    }
    leave_requests {
        int id PK
        int student_id FK
        date start_date
        date end_date
        varchar destination
        varchar reason
        enum status "PENDING | APPROVED | REJECTED | CANCELLED"
        int reviewed_by FK
        varchar review_note
        timestamp reviewed_at
    }
    notifications {
        int id PK
        int user_id FK
        varchar title
        varchar message
        boolean is_read
        timestamp created_at
    }
```

**Veritabanı seviyesindeki kısıtlar** (uygulamada bir hata olsa bile veri tutarlı kalır):

| Kısıt | Amaç |
|---|---|
| `uq_placements_active_student` + `active_student_id` üretilmiş sütunu | Öğrencinin **en fazla bir aktif yerleşimi**: sütun yalnızca `ACTIVE` kayıtlarda öğrenci id'sini, diğerlerinde `NULL` taşır; `UNIQUE` birden fazla `NULL`'a izin verir |
| `uq_rooms_dorm_number` | Aynı binada aynı oda numarası olamaz |
| `uq_users_username`, `uq_users_email`, `uq_students_no` | Kullanıcı adı, e-posta ve öğrenci numarası benzersiz |
| `chk_placements_dates`, `chk_leave_dates` | Bitiş tarihi başlangıçtan önce olamaz |
| `chk_placements_status_end` | `ENDED` yerleşimin bitiş tarihi olmalı, `ACTIVE` yerleşimin olmamalı |
| `chk_leave_reviewed_at` | Bekleyen (PENDING) talebin değerlendirme tarihi olamaz |
| `chk_rooms_capacity`, `chk_dormitories_floor`, `chk_students_class` | Kapasite 1-8, kat sayısı 1-50, sınıf 1-7 aralığında |
| `chk_users_username`, `chk_users_email` | Kullanıcı adı en az 3 karakter, e-posta biçimi geçerli |
| `ON DELETE RESTRICT` (oda, yerleşim) | Geçmiş kaydı olan oda / öğrenci silinemez |

---

## 7. Önemli mimari kararlar

| Karar | Gerekçe |
|---|---|
| **İş kuralları yalnızca servis katmanında** | Arayüz ve testler aynı kuralları kullanır; ekranlar yalnızca sonucu gösterir. Testler servisleri doğrudan çağırarak kuralları arayüzsüz doğrular. |
| **Rol kontrolü serviste (`Authorization`)** | Butonları gizlemek yeterli değildir; öğrenci hesabıyla personel işlemi servis seviyesinde reddedilir. |
| **`TransactionManager` ile iç içe transaction** | Bir servis başka bir servisi çağırdığında dıştaki transaction'a katılır; yarım kalmış işlem olmaz (ör. taşıma = eski yerleşimi bitir + yenisini aç + bildirim). |
| **`SELECT ... FOR UPDATE` satır kilidi** | Aynı odaya aynı anda iki yerleştirme yapılırsa ikincisi bekler ve kapasite aşılmaz. |
| **Kurallar hem serviste hem veritabanında** | Servis anlaşılır Türkçe mesaj verir; veritabanı kısıtları son savunma hattıdır. Kısıt hataları `DaoErrors` ile Türkçe mesajlara çevrilir. |
| **Gözlemciler aynı transaction içinde** | Bildirim kaydedilemezse işlem de geri alınır; veri ile bildirimler tutarlı kalır. |
| **BCrypt (maliyet 12)** | Şifreler geri çevrilemez biçimde ve her biri farklı rastgele salt ile saklanır. |
| **Veritabanı işleri arka plan iş parçacığında (`UiTasks`)** | Sorgu sürerken arayüz donmaz; sonuç JavaFX iş parçacığında ekrana yansıtılır. |
| **Ayrı test veritabanı (`yurt_db_test`)** | Testler her seferinde veritabanını sıfırdan kurar; gerçek veriler etkilenmez. |
