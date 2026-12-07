# Yurt Yönetim Sistemi - Yazılım Mimarisi Belgesi

Bu belge sistemin mimarisini, kullanılan tasarım desenlerini ve temel akışları diyagramlarla açıklar.
Diyagramlar [Mermaid](https://mermaid.js.org) ile yazılmıştır: GitHub'da ve IntelliJ'in Markdown
önizlemesinde doğrudan çizilir. Rapora eklemek için `docs/diyagramlar.html` dosyasını tarayıcıda açıp
yazdırabilir (PDF) veya diyagramların ekran görüntüsünü alabilirsiniz.

**İçindekiler**

1. [Kullanım durumları (Use-Case diyagramı)](#1-kullanım-durumları-use-case-diyagramı)
2. [Mimari genel bakış (katmanlı mimari)](#2-mimari-genel-bakış-katmanlı-mimari)
3. [Paketler ve sorumlulukları](#3-paketler-ve-sorumlulukları)
4. [Alan modeli - sınıf diyagramı](#4-alan-modeli---sınıf-diyagramı)
5. [Tasarım desenleri](#5-tasarım-desenleri)
6. [Akış (sequence) diyagramları](#6-akış-sequence-diyagramları)
7. [Veritabanı - ER diyagramı](#7-veritabanı---er-diyagramı)
8. [Önemli mimari kararlar](#8-önemli-mimari-kararlar)

---

## 1. Kullanım durumları (Use-Case diyagramı)

Sistemin iki aktörü vardır: **Öğrenci** ve **Personel**. Her kullanım durumu servis katmanında rol kontrolüyle
(`Authorization`) korunur; öğrenci hesabıyla personel işlemi yapılamaz. Kesikli oklar «include» ilişkisidir:
ok yönündeki kullanım durumu, kaynağın bir parçası olarak her seferinde çalışır.

```mermaid
flowchart LR
    ogr["👤 Öğrenci"]
    per["👤 Personel"]

    subgraph SYS["Yurt Yönetim Sistemi"]
        direction TB
        subgraph ORTAK["Ortak"]
            uc_login(["Giriş yap<br/>(kullanıcı adı / e-posta / öğrenci no)"])
            uc_pass(["Şifre değiştir"])
            uc_profile(["Profilini görüntüle,<br/>iletişim bilgilerini güncelle"])
            uc_notif(["Bildirimleri görüntüle / sil"])
        end
        subgraph OGR["Öğrenci işlemleri"]
            uc_room(["Odasını, kapasitesini ve<br/>oda arkadaşlarını görüntüle"])
            uc_leave(["İzin talebi oluştur<br/>(başlangıç, bitiş, yer, neden)"])
            uc_myleaves(["İzin taleplerini, durumlarını<br/>ve karar açıklamasını görüntüle"])
            uc_cancel(["İzin talebini iptal et"])
        end
        subgraph PER["Personel işlemleri"]
            uc_dash(["Genel bakış / doluluk bilgisi"])
            uc_dorm(["Bina yönetimi (CRUD)"])
            uc_rooms(["Oda yönetimi (CRUD, oda no / bina<br/>ile arama, durum değiştirme)"])
            uc_students(["Öğrenci yönetimi (kayıt, arama,<br/>düzenleme, pasifleştirme, silme)"])
            uc_detail(["Öğrenci detayı ve izin geçmişi"])
            uc_place(["Odaya yerleştir / oda değiştir /<br/>yerleşimi sonlandır"])
            uc_review(["İzin talebini onayla / reddet<br/>(isteğe bağlı açıklama)"])
            uc_range(["Tarih aralığında izinli<br/>öğrencileri listele"])
            uc_staff(["Personel yönetimi (CRUD)"])
        end
        uc_rules(["Yerleştirme kurallarını denetle<br/>(kapasite, cinsiyet, tek aktif oda)"])
        uc_send(["Bildirim gönder"])
    end

    ogr --- uc_login & uc_pass & uc_profile & uc_notif
    ogr --- uc_room & uc_leave & uc_myleaves & uc_cancel
    per --- uc_login & uc_pass & uc_profile & uc_notif
    per --- uc_dash & uc_dorm & uc_rooms & uc_students & uc_detail
    per --- uc_place & uc_review & uc_range & uc_staff

    uc_place -. «include» .-> uc_rules
    uc_students -. «include» .-> uc_rules
    uc_place -. «include» .-> uc_send
    uc_review -. «include» .-> uc_send
    uc_leave -. «include» .-> uc_send
    uc_cancel -. «include» .-> uc_send
```

| Aktör | Kullanım durumu | Uygulayan servis metodu |
|---|---|---|
| Ortak | Giriş yap | `AuthService.login` (Strategy: `UserLookupStrategy`) |
| Ortak | Profil / iletişim bilgisi güncelle | `ProfileService.getMyProfile`, `updateMyContact` |
| Öğrenci | Odası ve oda arkadaşları | `PlacementService.getMyRoom` |
| Öğrenci | İzin talebi oluştur / iptal et / listele | `LeaveRequestService.createRequest`, `cancel`, `getMyRequests` |
| Personel | Öğrenci kaydı (isteğe bağlı oda ile) | `StudentService.create`, `createAndPlace` |
| Personel | Öğrenci arama, detay ve izin geçmişi | `StudentService.getStudents`, `getDetail` |
| Personel | Oda CRUD ve arama | `RoomService.create/update/delete/getRooms` |
| Personel | Yerleştirme ve oda değiştirme | `PlacementService.placeStudent`, `transferStudent`, `endPlacement` |
| Personel | İzin onay / ret | `LeaveRequestService.approve`, `reject` |
| Personel | Tarih aralığında izinliler | `LeaveRequestService.getOnLeaveBetween` |
| Personel | Personel CRUD | `StaffService.create/update/delete/setActive` |

---

## 2. Mimari genel bakış (katmanlı mimari)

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
        svc["AuthService · ProfileService · DormitoryService · RoomService<br/>StudentService · StaffService · PlacementService<br/>LeaveRequestService · NotificationService · DashboardService"]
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
        sec["security<br/>(Session, BCrypt,<br/>giriş stratejileri)"]
        fac["factory<br/>(UserFactory, Factory Method)"]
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

## 3. Paketler ve sorumlulukları

| Paket | Sorumluluk | Önemli sınıflar |
|---|---|---|
| `com.yurt.app` | Uygulamanın başlatılması | `Launcher`, `YurtApp` |
| `com.yurt.config` | Veritabanı bağlantısı (Singleton) | `DatabaseConnection` |
| `com.yurt.model` | Varlık sınıfları ve sabit değer listeleri (enum) | `User`, `Student`, `Staff`, `Dormitory`, `Room`, `Placement`, `LeaveRequest`, `Notification` |
| `com.yurt.model.state` | İzin talebi durumları (State) | `LeaveRequestState`, `PendingState`, `ApprovedState`, `RejectedState`, `CancelledState` |
| `com.yurt.dao` | SQL sorguları, transaction yönetimi (Template Method) | `BaseDao<T>`, `*Dao`, `TransactionManager` |
| `com.yurt.service` | İş kuralları, yetki kontrolü | `*Service` (`StaffService`, `ProfileService` dahil), `Authorization`, `AccountRules`, `BusinessRuleException` |
| `com.yurt.factory` | Rol bilgisine göre kullanıcı nesnesi üretimi (Factory Method) | `UserFactory` (soyut), `StudentFactory`, `StaffFactory` |
| `com.yurt.observer` | İzin talebi olaylarının dinlenmesi (Observer) | `LeaveRequestSubject`, `LeaveRequestObserver`, `NotificationObserver`, `LoggingObserver` |
| `com.yurt.security` | Oturum (Singleton) ve şifre hash'leme | `Session`, `PasswordHasher` |
| `com.yurt.security.lookup` | Giriş tanımlayıcısından kullanıcı bulma (Strategy) | `UserLookupStrategy`, `UsernameLookupStrategy`, `EmailLookupStrategy`, `StudentNoLookupStrategy` |
| `com.yurt.ui` | JavaFX ekranları ve yardımcıları | `SceneNavigator`, `HomeController`, `*Controller`, `UiTasks`, `FormDialog` |

---

## 4. Alan modeli - sınıf diyagramı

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
        -String address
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
        -String features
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

## 5. Tasarım desenleri

| Desen | Tür | Nerede | Çözdüğü problem |
|---|---|---|---|
| **Singleton** | Yaratımsal | `DatabaseConnection`, `Session` | Uygulama boyunca tek bağlantı ve tek oturum bilgisi |
| **Factory Method** | Yaratımsal | `UserFactory` (soyut) → `StudentFactory`, `StaffFactory` | Rol bilgisine göre doğru kullanıcı sınıfını, `if/switch` olmadan alt sınıflara ürettirmek |
| **Template Method** | Davranışsal | `BaseDao<T>` | JDBC işlemlerindeki tekrarlanan kodu tek yerde toplamak |
| **State** | Davranışsal | `model.state` | İzin talebinin durumuna göre değişen davranışları yönetmek |
| **Observer** | Davranışsal | `observer` + `LeaveRequestService` | Talep değişince bildirim/log gibi işleri servisten ayırmak |
| **Strategy** | Davranışsal | `security.lookup` + `AuthService` | Kullanıcı adı / e-posta / öğrenci no ile girişi, birbirinin yerine geçebilen algoritmalara ayırmak |
| *Katmanlı mimari, MVC, DAO* | Mimari | Tüm proje | Sorumlulukların katmanlara ayrılması |

Zorunlu desenler (Singleton, Factory, Observer, State) dışında kullanılan **ek desenler: Template Method
(§5.3) ve Strategy (§5.6)**. Her ikisi de gerçek bir problemi çözer ve testlerle doğrulanır.

### Soyut sınıflar

| Soyut sınıf | Somut alt sınıflar | Ortak davranış (alt sınıflara bırakılan adım) |
|---|---|---|
| `User` | `Student`, `Staff` | Kimlik, iletişim, aktiflik alanları, `getFullName()`, `equals/hashCode` (alt sınıf: `getRole()`) |
| `BaseDao<T>` | `UserDao`, `DormitoryDao`, `RoomDao`, `PlacementDao`, `LeaveRequestDao`, `NotificationDao` | JDBC iskeleti: bağlantı, parametre bağlama, sonuç dolaşma, hata çevirme (alt sınıf: `mapRow()`, CRUD) |
| `UserFactory` | `StudentFactory`, `StaffFactory` | Üretim akışı `newUser()`: üretilen nesnenin rolünü doğrular, varsayılanları uygular (alt sınıf: `createUser()`) |
| `HomeController` | `StudentHomeController`, `StaffHomeController` | Üst bar, menü, görünüm yükleme, bildirim sayacı, şifre değiştirme, çıkış (alt sınıf: menü ve karşılama) |

```mermaid
classDiagram
    class HomeController {
        <<abstract>>
        #initCommon(welcome, info)
        #showView(fxml)
        #onShowProfile()
        #onShowNotifications()
        #onChangePassword()
        #onLogout()
    }
    class StudentHomeController {
        -initialize()
        -onShowRoom()
        -onShowLeave()
    }
    class StaffHomeController {
        -initialize()
        -onShowRooms()
        -onShowStudents()
        -onShowStaff()
    }
    HomeController <|-- StudentHomeController
    HomeController <|-- StaffHomeController
```

### 5.1 Singleton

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

### 5.2 Factory Method

**Problem:** Veritabanından okunan kullanıcının rolü (`STUDENT` / `STAFF`) çalışma anında belli olur. Hangi
sınıfın oluşturulacağına karar veren `if/else` veya `switch` bloklarının kodun her yerine dağılması istenmez;
yeni bir kullanıcı türü eklemek mevcut kodu değiştirmeyi gerektirmemelidir.

**Çözüm (Factory Method):** Soyut yaratıcı `UserFactory`, ortak üretim akışını (`newUser()`) tanımlar ve hangi
somut sınıfın üretileceğini soyut `createUser()` metoduyla **alt sınıflara bırakır**. `StudentFactory` ve
`StaffFactory` bu metodu uygular. Rol → fabrika eşlemesi bir `EnumMap` kayıt tablosunda tutulur
(`UserFactory.register`), bu yüzden üretimde hiçbir `if/switch` yoktur. Yeni bir rol için yeni bir fabrika
alt sınıfı yazılıp kaydedilir; `UserDao` ve servisler değişmez.

`newUser()` aynı zamanda bir güvence içerir: alt sınıf yanlış rolde nesne üretirse `IllegalStateException`
fırlatılır (`UserFactoryTest`).

```mermaid
classDiagram
    class UserFactory {
        <<abstract>>
        -EnumMap REGISTRY$
        #createUser()* User
        +getRole()* Role
        +newUser() User
        +register(UserFactory)$
        +forRole(Role)$ UserFactory
        +create(Role)$ User
        +create(String roleCode)$ User
    }
    class StudentFactory {
        #createUser() User
        +getRole() Role
    }
    class StaffFactory {
        #createUser() User
        +getRole() Role
    }
    class User {
        <<abstract>>
        +getRole()* Role
    }
    class Student
    class Staff
    UserFactory <|-- StudentFactory
    UserFactory <|-- StaffFactory
    User <|-- Student
    User <|-- Staff
    StudentFactory ..> Student : üretir
    StaffFactory ..> Staff : üretir
    UserFactory ..> User : newUser()
    UserDao ..> UserFactory : mapRow() - rol sütununa göre
    StudentService ..> UserFactory : yeni öğrenci kaydı
    StaffService ..> UserFactory : yeni personel kaydı
    note for UserFactory "newUser():<br>1. user = createUser()  ← alt sınıf<br>2. rolü doğrula<br>3. varsayılanları uygula"
```

### 5.3 Template Method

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

### 5.4 State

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
    PENDING --> REJECTED : personel reddeder<br/>(açıklama isteğe bağlı)
    PENDING --> CANCELLED : öğrenci iptal eder
    APPROVED --> CANCELLED : öğrenci iptal eder<br/>[izin henüz başlamadıysa]
    APPROVED --> [*]
    REJECTED --> [*]
    CANCELLED --> [*]
```

### 5.5 Observer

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

### 5.6 Strategy

**Problem:** Kullanıcılar sisteme kullanıcı adı, e-posta **veya** öğrenci numarasıyla girebilmelidir. Her
tanımlayıcı farklı bir sorguyla aranır. Bu ayrım `AuthService` içinde `if (contains("@")) ... else if (rakamsa) ...`
şeklinde yazılsaydı, yeni bir giriş yöntemi (ör. TC kimlik no) eklemek giriş kodunu değiştirmeyi gerektirirdi.

**Çözüm:** Her arama yöntemi `UserLookupStrategy` arayüzünü uygulayan ayrı bir sınıftır. Strateji hem
tanımlayıcıyı işleyip işleyemeyeceğini (`supports`) hem de aramayı (`find`) kendisi bilir. `AuthService`
(bağlam / context) yalnızca stratejileri sırayla dener; hangi tanımlayıcı türünün yazıldığını bilmez.
Stratejiler yapıcı metotla verilir, testlerde farklı bir strateji listesi kullanılabilir.

| Strateji | `supports` | Arama |
|---|---|---|
| `StudentNoLookupStrategy` | yalnızca rakamlar | `UserDao.findByStudentNo` |
| `EmailLookupStrategy` | `@` içeriyor | `UserDao.findByEmail` (büyük/küçük harf duyarsız) |
| `UsernameLookupStrategy` | her zaman (son çare) | `UserDao.findByUsername` |

```mermaid
classDiagram
    class UserLookupStrategy {
        <<interface>>
        +name() String
        +supports(String identifier) boolean
        +find(String identifier) Optional~User~
    }
    class StudentNoLookupStrategy
    class EmailLookupStrategy
    class UsernameLookupStrategy
    class AuthService {
        -List~UserLookupStrategy~ lookupStrategies
        +login(identifier, password) User
        -findUser(identifier) Optional~User~
    }
    UserLookupStrategy <|.. StudentNoLookupStrategy
    UserLookupStrategy <|.. EmailLookupStrategy
    UserLookupStrategy <|.. UsernameLookupStrategy
    AuthService o-- "1..*" UserLookupStrategy : sırayla dener
    StudentNoLookupStrategy ..> UserDao
    EmailLookupStrategy ..> UserDao
    UsernameLookupStrategy ..> UserDao
```

---

## 6. Akış (sequence) diyagramları

### 6.1 Giriş

```mermaid
sequenceDiagram
    autonumber
    actor K as Kullanıcı
    participant LC as LoginController
    participant AS as AuthService
    participant LS as UserLookupStrategy
    participant UD as UserDao
    participant UF as UserFactory
    participant PH as PasswordHasher
    participant S as Session
    participant SN as SceneNavigator

    K->>LC: kullanıcı adı / e-posta / öğrenci no + şifre
    LC->>AS: login(identifier, password)
    Note right of LC: arka plan iş parçacığında (Task)
    loop Strategy: öğrenci no → e-posta → kullanıcı adı
        AS->>LS: supports(identifier)?
        LS->>UD: findByStudentNo / findByEmail / findByUsername
        UD->>UF: create(rs.role)
        UF-->>UD: Student / Staff (Factory Method)
        UD-->>LS: Optional#lt;User#gt;
        LS-->>AS: ilk bulunan kullanıcı
    end
    AS->>PH: verify(password, passwordHash)
    alt şifre yanlış veya kullanıcı yok
        AS-->>LC: AuthenticationException("Giriş bilgileri veya şifre hatalı.")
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

### 6.2 İzin talebinin onaylanması (State + Observer + Transaction)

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

### 6.3 Öğrencinin başka odaya taşınması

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

## 7. Veritabanı - ER diyagramı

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
        varchar address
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
        varchar features "özellikler (isteğe bağlı)"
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
| `uq_users_username`, `uq_users_email`, `uq_students_no`, `uq_staff_employee_no` | Kullanıcı adı, e-posta, öğrenci numarası ve sicil numarası benzersiz |
| `chk_placements_dates`, `chk_leave_dates` | Bitiş tarihi başlangıçtan önce olamaz |
| `chk_placements_status_end` | `ENDED` yerleşimin bitiş tarihi olmalı, `ACTIVE` yerleşimin olmamalı |
| `chk_leave_reviewed_at` | Bekleyen (PENDING) talebin değerlendirme tarihi olamaz |
| `chk_rooms_capacity`, `chk_dormitories_floor`, `chk_students_class` | Kapasite 1-8, kat sayısı 1-50, sınıf 1-7 aralığında |
| `chk_users_username`, `chk_users_email` | Kullanıcı adı en az 3 karakter, e-posta biçimi geçerli |
| `ON DELETE RESTRICT` (oda, yerleşim) | Geçmiş kaydı olan oda / öğrenci silinemez |

---

## 8. Önemli mimari kararlar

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
| **Geçmişi olan kayıt silinmez, kapatılır** | Tüm varlıklar için CRUD vardır; ancak geçmişi bozacak silmeler engellenir ve yerine "yumuşak" işlem önerilir: yerleşim geçmişi olan öğrenci → pasifleştirme; yerleşim → sonlandırma (`ENDED`); izin talebi → iptal (`CANCELLED`); yerleşim geçmişi olan oda → `Kapalı` durumu. Geçmişi olmayan öğrenci, oda, bina, personel ve bildirimler kalıcı olarak silinebilir. |

**Varlık bazında CRUD özeti:**

| Varlık | Create | Read | Update | Delete |
|---|---|---|---|---|
| Bina | `DormitoryService.create` | `getAll` | `update` | `delete` (odası yoksa) |
| Oda | `RoomService.create` | `getRooms` | `update`, `changeStatus` | `delete` (yerleşim geçmişi yoksa) |
| Öğrenci | `StudentService.create`, `createAndPlace` | `getStudents`, `getDetail` | `update`, `resetPassword`, `setActive` | `delete` (yerleşim geçmişi yoksa) |
| Personel | `StaffService.create` | `getAll` | `update`, `resetPassword`, `setActive` | `delete` (kendisi / son aktif personel değilse) |
| Yerleşim | `PlacementService.placeStudent` | `getActivePlacements`, `getMyRoom` | `transferStudent`, `endPlacement` | — (sonlandırılır; geçmiş korunur) |
| İzin talebi | `LeaveRequestService.createRequest` | `getMyRequests`, `getRequests`, `getOnLeaveBetween` | `approve`, `reject`, `cancel` | — (iptal edilir; geçmiş korunur) |
| Bildirim | Observer / servisler | `NotificationService.getMyNotifications` | `markRead`, `markAllRead` | `delete`, `deleteAllRead` |
