package com.yurt.service;

import com.yurt.dao.LeaveRequestDao;
import com.yurt.dao.PlacementDao;
import com.yurt.model.LeaveRequest;
import com.yurt.model.LeaveStatus;
import com.yurt.model.Notification;
import com.yurt.model.state.InvalidStateTransitionException;
import com.yurt.observer.LeaveRequestEvent;
import com.yurt.support.DatabaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * İzin talepleri: iş kuralları, State geçişleri ve Observer bildirimleri.
 * <p>
 * Yeni talepler bugünden 100 gün sonrasına açılır; böylece testler hangi gün çalıştırılırsa
 * çalıştırılsın örnek verideki talepler (#1: 19-21.12.2026) ile çakışmaz.
 */
@DisplayName("İzin talepleri (LeaveRequestService: State + Observer)")
class LeaveRequestServiceTest extends DatabaseTest {

    /** Örnek veri: Zeynep'in bekleyen talebi. */
    private static final int SEED_PENDING_ZEYNEP = 1;
    /** Örnek veri: Mehmet'in geçmişte kalmış onaylı izni. */
    private static final int SEED_PAST_APPROVED_MEHMET = 2;

    private final LeaveRequestService service = LeaveRequestService.createDefault();
    private final NotificationService notifications = new NotificationService();
    private final LocalDate base = LocalDate.now().plusDays(100);

    private LeaveRequest createAsZeynep() {
        loginAsStudent("ogrenci1");
        return service.createRequest(base, base.plusDays(2), "Ankara", "Kardeşimin düğünü");
    }

    @Nested
    @DisplayName("Talep oluşturma")
    class Create {

        @Test
        @DisplayName("Geçerli talep 'Beklemede' olarak kaydedilir")
        void valid() {
            LeaveRequest r = createAsZeynep();
            assertEquals(LeaveStatus.PENDING, r.getStatus());
            assertEquals(3, r.getDayCount());
            assertTrue(service.getMyRequests().stream().anyMatch(x -> x.getId().equals(r.getId())));
        }

        @Test
        @DisplayName("Geçmiş başlangıç, ters tarih, 30 günden uzun süre ve boş alanlar reddedilir")
        void invalidInput() {
            loginAsStudent("ogrenci1");
            LocalDate today = LocalDate.now();
            assertThrows(BusinessRuleException.class, () -> service.createRequest(today.minusDays(1), today.plusDays(1), "İzmir", "Aile"));
            assertThrows(BusinessRuleException.class, () -> service.createRequest(base.plusDays(5), base.plusDays(3), "İzmir", "Aile"));
            assertThrows(BusinessRuleException.class, () -> service.createRequest(base, base.plusDays(LeaveRequestService.MAX_DAYS), "İzmir", "Aile"));
            assertThrows(BusinessRuleException.class, () -> service.createRequest(base, base.plusDays(1), "  ", "Aile"));
            assertThrows(BusinessRuleException.class, () -> service.createRequest(base, base.plusDays(1), "İzmir", " "));
        }

        @Test
        @DisplayName("Tarihleri çakışan ikinci talep reddedilir")
        void overlapping() {
            createAsZeynep();
            assertThrows(BusinessRuleException.class,
                    () -> service.createRequest(base.plusDays(1), base.plusDays(4), "Bursa", "Gezi"));
        }

        @Test
        @DisplayName("Yurtta kalmayan öğrenci talep oluşturamaz")
        void notResident() {
            loginAsStudent("ogrenci4"); // Can: yerleşimsiz
            assertThrows(BusinessRuleException.class, () -> service.createRequest(base, base.plusDays(1), "İzmir", "Aile"));
        }

        @Test
        @DisplayName("Personel talep oluşturamaz")
        void staffCannotCreate() {
            loginAsStaff();
            assertThrows(BusinessRuleException.class, () -> service.createRequest(base, base.plusDays(1), "İzmir", "Aile"));
        }
    }

    @Nested
    @DisplayName("Değerlendirme (State geçişleri)")
    class Review {

        @Test
        @DisplayName("Personel onaylar; onaylanan talep tekrar onaylanamaz")
        void approve() {
            int id = createAsZeynep().getId();
            loginAsStaff();
            LeaveRequest approved = service.approve(id, "İyi yolculuklar.");
            assertEquals(LeaveStatus.APPROVED, approved.getStatus());
            assertEquals("İyi yolculuklar.", approved.getReviewNote());
            assertThrows(InvalidStateTransitionException.class, () -> service.approve(id, null));
        }

        @Test
        @DisplayName("Ret açıklaması isteğe bağlıdır; boş açıklama kaydedilmez; reddedilen talep onaylanamaz")
        void reject() {
            loginAsStaff();
            LeaveRequest rejected = service.reject(SEED_PENDING_ZEYNEP, "  ");
            assertEquals(LeaveStatus.REJECTED, rejected.getStatus());
            assertNull(rejected.getReviewNote());
            assertThrows(InvalidStateTransitionException.class, () -> service.approve(SEED_PENDING_ZEYNEP, null));
            assertThrows(InvalidStateTransitionException.class, () -> service.reject(SEED_PENDING_ZEYNEP, "Sınav haftası"));
        }

        @Test
        @DisplayName("Ret açıklaması yazılırsa kaydedilir ve öğrenciye iletilir")
        void rejectWithNote() {
            loginAsStaff();
            assertEquals("Sınav haftası", service.reject(SEED_PENDING_ZEYNEP, "Sınav haftası").getReviewNote());
        }

        @Test
        @DisplayName("Öğrenci onaylayamaz")
        void studentCannotApprove() {
            loginAsStudent("ogrenci1");
            assertThrows(BusinessRuleException.class, () -> service.approve(SEED_PENDING_ZEYNEP, null));
        }
    }

    @Nested
    @DisplayName("İptal")
    class Cancel {

        @Test
        @DisplayName("Öğrenci gelecekteki onaylı talebini iptal edebilir")
        void cancelApprovedFuture() {
            int id = createAsZeynep().getId();
            loginAsStaff();
            service.approve(id, null);
            loginAsStudent("ogrenci1");
            assertEquals(LeaveStatus.CANCELLED, service.cancel(id).getStatus());
        }

        @Test
        @DisplayName("Geçmiş onaylı izin ve reddedilen talep iptal edilemez")
        void cannotCancel() {
            loginAsStudent("ogrenci3");
            assertThrows(InvalidStateTransitionException.class, () -> service.cancel(SEED_PAST_APPROVED_MEHMET));

            loginAsStaff();
            service.reject(SEED_PENDING_ZEYNEP, "Uygun değil");
            loginAsStudent("ogrenci1");
            assertThrows(InvalidStateTransitionException.class, () -> service.cancel(SEED_PENDING_ZEYNEP));
        }

        @Test
        @DisplayName("Başkasının talebi ve personel tarafından iptal yapılamaz")
        void onlyOwner() {
            loginAsStudent("ogrenci3"); // Mehmet, Zeynep'in talebini iptal etmeye çalışıyor
            assertThrows(BusinessRuleException.class, () -> service.cancel(SEED_PENDING_ZEYNEP));
            loginAsStaff();
            assertThrows(BusinessRuleException.class, () -> service.cancel(SEED_PENDING_ZEYNEP));
        }
    }

    @Nested
    @DisplayName("Bildirimler (Observer)")
    class Observers {

        @Test
        @DisplayName("Yeni talep personele, karar öğrenciye bildirim olarak gider")
        void notifications() {
            loginAsStaff();
            int staffUnreadBefore = notifications.countMyUnread();

            int id = createAsZeynep().getId();
            loginAsStaff();
            assertEquals(staffUnreadBefore + 1, notifications.countMyUnread());
            service.reject(id, "Sınav haftası");

            loginAsStudent("ogrenci1");
            Notification latest = notifications.getMyNotifications().getFirst();
            assertEquals("İzin talebiniz reddedildi", latest.getTitle());
            assertTrue(latest.getMessage().contains("Sınav haftası"), latest.getMessage());
        }

        @Test
        @DisplayName("Okundu işaretleme okunmamış sayısını sıfırlar")
        void markAllRead() {
            createAsZeynep();
            loginAsStaff();
            assertTrue(notifications.countMyUnread() > 0);
            notifications.markAllRead();
            assertEquals(0, notifications.countMyUnread());
        }

        @Test
        @DisplayName("Eklenen gözlemci her olayı doğru türde alır")
        void customObserver() {
            List<LeaveRequestEvent.Type> received = new ArrayList<>();
            service.attach(e -> received.add(e.type()));

            int id = createAsZeynep().getId();
            loginAsStaff();
            service.approve(id, null);
            loginAsStudent("ogrenci1");
            service.cancel(id);

            assertEquals(List.of(LeaveRequestEvent.Type.CREATED, LeaveRequestEvent.Type.APPROVED,
                    LeaveRequestEvent.Type.CANCELLED), received);
        }

        @Test
        @DisplayName("Gözlemci hata verirse talep de kaydedilmez (aynı transaction, rollback)")
        void observerFailureRollsBack() {
            loginAsStudent("ogrenci1");
            LeaveRequestService failing = new LeaveRequestService(new LeaveRequestDao(), new PlacementDao());
            failing.attach(e -> {
                throw new IllegalStateException("Bildirim servisi çalışmıyor");
            });
            int before = service.getMyRequests().size();

            assertThrows(IllegalStateException.class,
                    () -> failing.createRequest(base, base.plusDays(1), "Antalya", "Tatil"));
            assertEquals(before, service.getMyRequests().size());
        }
    }

    @Nested
    @DisplayName("Tarih aralığında izinliler")
    class OnLeaveBetween {

        @Test
        @DisplayName("Aralıkla en az bir gün çakışan onaylı izinler listelenir; bekleyenler listelenmez")
        void overlapping() {
            Integer id = createAsZeynep().getId(); // base .. base+2, bekliyor
            loginAsStaff();
            assertTrue(service.getOnLeaveBetween(base, base.plusDays(5)).isEmpty());

            service.approve(id, null);
            assertEquals(List.of(id), service.getOnLeaveBetween(base.plusDays(2), base.plusDays(5)).stream()
                    .map(LeaveRequest::getId).toList());
            assertEquals(List.of(id), service.getOnLeaveBetween(base.minusDays(3), base).stream()
                    .map(LeaveRequest::getId).toList());
            assertTrue(service.getOnLeaveBetween(base.plusDays(3), base.plusDays(9)).isEmpty());
        }

        @Test
        @DisplayName("Ters tarih aralığı reddedilir; öğrenci bu listeyi göremez")
        void rules() {
            loginAsStaff();
            assertThrows(BusinessRuleException.class, () -> service.getOnLeaveBetween(base, base.minusDays(1)));
            loginAsStudent("ogrenci1");
            assertThrows(BusinessRuleException.class, () -> service.getOnLeaveBetween(base, base));
        }
    }
}
