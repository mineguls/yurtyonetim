# Yurt Yönetim Sistemi

Yazılım Mimarisi dersi kapsamında geliştirilen, öğrenci yurdu yönetimi için masaüstü uygulaması.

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
| Factory | `UserFactory` |
| Template Method | `BaseDao<T>` (ortak JDBC akışı, alt sınıfta `mapRow`) |
| State | `model.state` – izin talebi durumları (`PendingState`, `ApprovedState`, …) |
| Observer | `LeaveRequestService` (özne) → `NotificationObserver`, `LoggingObserver` |

Ayrıntılı mimari belgesi (katman, sınıf, desen, akış ve ER diyagramları): **[docs/MIMARI.md](docs/MIMARI.md)**.
Aynı belgenin PDF hali: `docs/MIMARI.pdf`. Diyagramları tarayıcıda görmek için `docs/diyagramlar.html`.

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
- **Binalar / Odalar:** ekleme, düzenleme, silme (iş kurallarıyla korunur); oda durumu (Müsait / Bakımda / Kapalı).
- **Öğrenciler:** arama, yeni kayıt, düzenleme, şifre sıfırlama, hesabı pasifleştirme.
- **Yerleştirme:** öğrenciyi uygun odaya yerleştirme, başka odaya taşıma (tek transaction), yerleşimi sonlandırma. Her işlemde öğrenciye bildirim gider.
- **İzin Talepleri:** onaylama / reddetme (State deseni).

**Öğrenci**
- **Odam:** kaldığı oda bilgisi.
- **İzin Taleplerim:** talep oluşturma ve iptal.
- **Bildirimler.**

**Ortak**
- **Şifre Değiştir** (üst çubuk): kullanıcı mevcut şifresini doğrulayarak kendi şifresini değiştirir; değişiklik sonrası kendisine bildirim gider.

## Testler

Testler JUnit 5 ile yazılmıştır (`src/test/java`). Toplam 77 test:

| Tür | Sınıflar | Veritabanı |
|---|---|---|
| Birim testleri | `LeaveRequestStateTest` (State deseni), `UserFactoryTest` (Factory), `PasswordHasherTest` (BCrypt), `ModelRulesTest` | Gerekmez |
| Servis (entegrasyon) testleri | `AuthServiceTest`, `DormitoryServiceTest`, `RoomServiceTest`, `StudentServiceTest`, `PlacementServiceTest`, `LeaveRequestServiceTest` (State + Observer), `DashboardServiceTest` | `yurt_db_test` |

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
