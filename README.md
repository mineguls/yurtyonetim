# Yurt Yönetim Sistemi

Öğrenci yurdu yönetimi için masaüstü uygulaması.

**Amaç:** Yurt personelinin bina, oda, öğrenci ve yerleştirme işlemlerini; öğrencilerin ise oda bilgilerini ve
izin taleplerini tek bir sistem üzerinden, rol bazlı yetkilendirme ve tutarlı (transaction'lı) veri ile yönetmesi.

## Ekip

| Ad Soyad | Rol | GitHub |
|---|---|---|
| Mine Gül Yektaş | Geliştirici | [@mineguls](https://github.com/mineguls) |
| Nazlı Palabıyık | Geliştirici | [@NazliPalabiyik](https://github.com/NazliPalabiyik) |
| Mesude Karataş | Geliştirici | [@mesudekaratas](https://github.com/mesudekaratas)  |

## Teknolojiler

- Java 25
- JavaFX 25 (FXML)
- MySQL 8 + JDBC (mysql-connector-j)
- BCrypt (jbcrypt) ile şifre hash'leme
- JUnit 5 (birim ve entegrasyon testleri)
- Maven

## Mimari ve Paket Yapısı

```
com.yurt
├── app          Uygulama giriş noktası (Launcher, YurtApp)
├── config       Veritabanı bağlantısı (Singleton)
├── model        Alan sınıfları (User → Student, Staff)
│   └── state    State deseni (izin talebi durumları)
├── dao          Veri erişim katmanı (BaseDao<T> ve somut DAO'lar, TransactionManager)
├── service      İş kuralları (Auth, Room, Placement, LeaveRequest, Notification)
├── factory      Factory deseni (UserFactory)
├── observer     Observer deseni (izin olayları → bildirimler)
├── security     Oturum (Session – Singleton), şifre hash'leme
└── ui           JavaFX denetleyicileri ve ekran geçişleri
```

Katmanlar: `ui → service → dao → veritabanı`. Arayüz doğrudan DAO veya JDBC kullanmaz.

### Kullanılan Tasarım Desenleri

| Desen | Sınıf |
|---|---|
| Singleton | `DatabaseConnection`, `Session` |
| Factory Method | `UserFactory` (soyut) → `StudentFactory`, `StaffFactory` (rol → fabrika kayıt tablosu, `if/switch` yok) |
| Template Method *(ek)* | `BaseDao<T>` (ortak JDBC akışı, alt sınıfta `mapRow`) |
| Strategy *(ek)* | `security.lookup` – kullanıcı adı / e-posta / öğrenci no ile giriş stratejileri |
| State | `model.state` – izin talebi durumları (`PendingState`, `ApprovedState`, …) |
| Observer | `LeaveRequestService` (özne) → `NotificationObserver`, `LoggingObserver` |

Soyut sınıflar: `User` (→ `Student`, `Staff`), `BaseDao<T>` (→ 6 DAO), `UserFactory` (→ `StudentFactory`, `StaffFactory`),
`HomeController` (→ `StudentHomeController`, `StaffHomeController`).

<<<<<<< HEAD
**UML ve tasarım deseni dokümantasyonu (PDF):** 
[Yurt_Yonetim_UML_Dokumantasyon1.pdf](Yurt_Yonetim_UML_Dokumantasyon1.pdf)

Ayrıntılı mimari belgesi (Use-Case, katman, sınıf, desen, sequence ve ER diyagramları): **[docs/MIMARI.md](docs/MIMARI.md)**.
Diyagramları tarayıcıda görmek / PDF olarak yazdırmak için `docs/diyagramlar.html` dosyasını açın.

=======
>>>>>>> 8da56b2 (Hatalı mimari dokümanları ve diyagramlar kaldırıldı)
## Veritabanı

Tablolar: `users`, `students`, `staff`, `dormitories`, `rooms`, `placements`, `leave_requests`, `notifications`.

- `students` ve `staff`, `users` ile 1-1 ilişkilidir (kalıtımın tablo karşılığı).
- `placements.active_student_id` üretilmiş sütunu ve bu sütundaki UNIQUE kısıtı sayesinde
  bir öğrencinin aynı anda yalnızca **bir aktif** yerleşimi olabilir.

## Kurulum

1. **Veritabanını oluşturun** (MySQL 8.0.16+):
   ```bash
   mysql -u root -p < db/schema.sql
   mysql -u root -p yurt_db < db/seed.sql
   ```
   Daha önce kurulmuş bir `yurt_db`'yi verileri silmeden güncellemek için (adres ve oda özellikleri sütunları):
   ```bash
   mysql -u root -p yurt_db < db/migration_v2.sql
   ```
2. **Bağlantı ayarları:** `config.properties.example` dosyasını proje köküne
   `config.properties` adıyla kopyalayın ve MySQL kullanıcı adı/şifrenizi girin.
   (Bu dosya `.gitignore`'dadır.)
3. **Çalıştırın:**
   ```bash
   mvn clean javafx:run
   ```
   veya IntelliJ'de `com.yurt.app.Launcher` sınıfını çalıştırın.

## Özellikler

**Personel**
- **Genel Bakış:** doluluk oranı, boş yatak, yerleşimsiz öğrenci, bekleyen ve bugün izinli sayıları; bina bazında doluluk çubukları; son bekleyen izin talepleri.
- **Binalar:** ekleme, düzenleme, silme (iş kurallarıyla korunur).
- **Odalar:** ekleme (oda no, kat, kapasite, bina, özellikler), düzenleme, silme; oda no / bina / özellik ile arama, bina filtresi; doluluk ve durum (Müsait / Bakımda / Kapalı).
- **Öğrenciler:** ad, soyad, öğrenci no, **oda no**, bölüm veya e-posta ile arama; yeni kayıt (isteğe bağlı oda seçimiyle, tek transaction); düzenleme; **detay ve izin/oda geçmişi**; şifre sıfırlama; pasifleştirme; silme (yerleşim geçmişi yoksa).
- **Yerleştirme:** öğrenciyi uygun odaya yerleştirme (oda doluysa / cinsiyet uymuyorsa / öğrencinin zaten aktif odası varsa engellenir ve mesaj gösterilir), başka odaya taşıma (tek transaction), yerleşimi sonlandırma. Her işlemde öğrenciye bildirim gider.
- **İzin Talepleri:** duruma göre listeleme, detay, onaylama / reddetme (State deseni) ve isteğe bağlı karar açıklaması; **seçilen tarih aralığında izinli öğrencileri listeleme**.
- **Personel:** personel hesabı ekleme, düzenleme, şifre sıfırlama, aktif/pasif, silme (kendi hesabı ve son aktif personel korunur).

**Öğrenci**
- **Odam:** yurt, oda no, kat, kapasite, doluluk, oda özellikleri ve **oda arkadaşlarının** temel bilgileri (ad soyad, bölüm, sınıf; iletişim bilgileri paylaşılmaz).
- **İzin Taleplerim:** talep oluşturma (başlangıç, bitiş, gidilecek yer, neden), durum ve personelin karar açıklamasını görme, geçmiş talepleri listeleme, iptal.

**Ortak**
- **Giriş:** kullanıcı adı, e-posta **veya** öğrenci numarası + şifre (Strategy deseni).
- **Profilim:** kayıt bilgilerini görme; e-posta, telefon ve adresi güncelleme.
- **Bildirimler:** görüntüleme, okundu işaretleme, silme.
- **Şifre Değiştir** (üst çubuk): kullanıcı mevcut şifresini doğrulayarak kendi şifresini değiştirir; değişiklik sonrası kendisine bildirim gider.

## Testler

Testler JUnit 5 ile yazılmıştır (`src/test/java`). Toplam 96 test:

| Tür | Sınıflar | Veritabanı |
|---|---|---|
| Birim testleri | `LeaveRequestStateTest` (State deseni), `UserFactoryTest` (Factory Method), `PasswordHasherTest` (BCrypt), `ModelRulesTest` | Gerekmez |
| Servis (entegrasyon) testleri | `AuthServiceTest` (Strategy), `ProfileServiceTest`, `DormitoryServiceTest`, `RoomServiceTest`, `StudentServiceTest`, `StaffServiceTest`, `PlacementServiceTest`, `LeaveRequestServiceTest` (State + Observer), `DashboardServiceTest` | `yurt_db_test` |

Servis testleri **ayrı bir test veritabanı** kullanır; gerçek `yurt_db` verilerinize dokunmaz:

1. `config.test.properties.example` dosyasını `config.test.properties` adıyla kopyalayıp MySQL şifrenizi yazın.
2. Testleri çalıştırın:
   ```powershell
   mvn test
   ```
   IntelliJ'de: `src/test/java` klasörüne sağ tıklayıp **Run 'All Tests'**.

Nasıl çalışır:
- Her testten önce `db/schema.sql` ve `db/seed.sql` okunup `yurt_db_test` adıyla yeniden kurulur; testler birbirinden bağımsızdır.
- Güvenlik için veritabanı adı `_test` ile bitmiyorsa testler çalışmayı reddeder.
- `config.test.properties` yoksa veritabanı testleri hata vermeden **atlanır**, birim testleri yine çalışır.
- Tarihler çalıştırıldığı güne göre hesaplanır; testler ileriki tarihlerde de geçer.

## Test Hesapları

| Rol | Kullanıcı adı | Şifre |
|---|---|---|
| Personel | `personel` | `personel123` |
| Öğrenci | `ogrenci1` … `ogrenci4` | `ogrenci123` |

Öğrenciler kullanıcı adı yerine e-posta (örn. `zeynep.kaya@ogr.edu.tr`) veya öğrenci numarasıyla (örn. `2023001`) da giriş yapabilir.
