package com.yurt.service;

import com.yurt.dao.LeaveRequestDao;
import com.yurt.dao.PlacementDao;
import com.yurt.dao.TransactionManager;
import com.yurt.model.LeaveRequest;
import com.yurt.model.LeaveStatus;
import com.yurt.model.Staff;
import com.yurt.model.Student;
import com.yurt.observer.LeaveRequestEvent;
import com.yurt.observer.LeaveRequestObserver;
import com.yurt.observer.LeaveRequestSubject;
import com.yurt.observer.LoggingObserver;
import com.yurt.observer.NotificationObserver;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * İzin talebi iş kuralları.
 * <p>
 * Desenler:
 * <ul>
 *   <li><b>State</b>: Onay/ret/iptal geçişlerinin geçerliliğine talebin durum nesnesi karar verir.</li>
 *   <li><b>Observer</b>: Bu servis özne (subject) rolündedir; her olayda kayıtlı gözlemcileri haberdar eder.</li>
 * </ul>
 * Gözlemciler transaction içinde çağrılır: bildirim yazılamazsa talep değişikliği de geri alınır.
 */
public class LeaveRequestService implements LeaveRequestSubject {

    public static final int MAX_DAYS = 30;
    public static final int MAX_DESTINATION_LENGTH = 150;
    public static final int MAX_TEXT_LENGTH = 500;

    private final LeaveRequestDao leaveRequestDao;
    private final PlacementDao placementDao;
    private final List<LeaveRequestObserver> observers = new CopyOnWriteArrayList<>();

    public LeaveRequestService(LeaveRequestDao leaveRequestDao, PlacementDao placementDao) {
        this.leaveRequestDao = leaveRequestDao;
        this.placementDao = placementDao;
    }

    /** Varsayılan gözlemcilerle (bildirim + günlük) yapılandırılmış servis üretir. */
    public static LeaveRequestService createDefault() {
        LeaveRequestService service = new LeaveRequestService(new LeaveRequestDao(), new PlacementDao());
        service.attach(new NotificationObserver());
        service.attach(new LoggingObserver());
        return service;
    }

    // ------------------------------------------------------------------
    // Observer: özne (subject) metotları
    // ------------------------------------------------------------------

    @Override
    public void attach(LeaveRequestObserver observer) {
        if (observer != null && !observers.contains(observer)) {
            observers.add(observer);
        }
    }

    @Override
    public void detach(LeaveRequestObserver observer) {
        observers.remove(observer);
    }

    @Override
    public void notifyObservers(LeaveRequestEvent event) {
        for (LeaveRequestObserver observer : observers) {
            observer.onLeaveRequestEvent(event);
        }
    }

    // ------------------------------------------------------------------
    // Sorgular
    // ------------------------------------------------------------------

    /** Oturumdaki öğrencinin talepleri. */
    public List<LeaveRequest> getMyRequests() {
        return leaveRequestDao.findByStudent(Authorization.requireStudent().getId());
    }

    /** Personel için talepler; status null ise tümü. */
    public List<LeaveRequest> getRequests(LeaveStatus status) {
        Authorization.requireStaff();
        return status == null ? leaveRequestDao.findAll() : leaveRequestDao.findByStatus(status);
    }

    /**
     * Verilen tarih aralığında (en az bir gün) izinli olan öğrencilerin onaylı izinleri.
     * Örn. 10-12 Aralık sorgusu, 8-10 Aralık arasındaki onaylı izni de döndürür.
     */
    public List<LeaveRequest> getOnLeaveBetween(LocalDate from, LocalDate to) {
        Authorization.requireStaff();
        if (from == null || to == null) {
            throw new BusinessRuleException("Başlangıç ve bitiş tarihleri seçilmelidir.");
        }
        if (to.isBefore(from)) {
            throw new BusinessRuleException("Bitiş tarihi başlangıç tarihinden önce olamaz.");
        }
        return leaveRequestDao.findApprovedOverlapping(from, to);
    }

    // ------------------------------------------------------------------
    // İşlemler
    // ------------------------------------------------------------------

    /** Oturumdaki öğrenci adına yeni izin talebi oluşturur. */
    public LeaveRequest createRequest(LocalDate start, LocalDate end, String destination, String reason) {
        Student student = Authorization.requireStudent();
        validateNewRequest(start, end, destination, reason);

        return TransactionManager.inTransaction(() -> {
            if (placementDao.findActiveByStudent(student.getId()).isEmpty()) {
                throw new BusinessRuleException("Yurtta kalmayan öğrenciler izin talebi oluşturamaz.");
            }
            if (leaveRequestDao.countOverlapping(student.getId(), start, end) > 0) {
                throw new BusinessRuleException(
                        "Bu tarihlerle çakışan bekleyen veya onaylanmış bir izin talebiniz zaten var.");
            }
            LeaveRequest r = new LeaveRequest();
            r.setStudentId(student.getId());
            r.setStartDate(start);
            r.setEndDate(end);
            r.setDestination(destination.trim());
            r.setReason(reason.trim());
            r.setStatus(LeaveStatus.PENDING);
            leaveRequestDao.insert(r);

            LeaveRequest saved = leaveRequestDao.findById(r.getId()).orElse(r);
            notifyObservers(new LeaveRequestEvent(LeaveRequestEvent.Type.CREATED, saved));
            return saved;
        });
    }

    /** Personel talebi onaylar (not isteğe bağlı). */
    public LeaveRequest approve(int requestId, String note) {
        Staff staff = Authorization.requireStaff();
        validateNote(note);
        return transition(requestId, LeaveRequestEvent.Type.APPROVED, r -> r.approve(staff.getId(), note));
    }

    /** Personel talebi reddeder (açıklama isteğe bağlı; yazılırsa öğrenciye iletilir). */
    public LeaveRequest reject(int requestId, String note) {
        Staff staff = Authorization.requireStaff();
        validateNote(note);
        return transition(requestId, LeaveRequestEvent.Type.REJECTED, r -> r.reject(staff.getId(), note));
    }

    /** Öğrenci kendi talebini iptal eder. */
    public LeaveRequest cancel(int requestId) {
        Student student = Authorization.requireStudent();
        return transition(requestId, LeaveRequestEvent.Type.CANCELLED, r -> {
            if (r.getStudentId() != student.getId()) {
                throw new BusinessRuleException("Yalnızca kendi izin talebinizi iptal edebilirsiniz.");
            }
            r.cancel();
        });
    }

    /**
     * Ortak akış: talebi kilitle → durum geçişini uygula (State) → kaydet → gözlemcileri haberdar et (Observer).
     */
    private LeaveRequest transition(int requestId, LeaveRequestEvent.Type eventType,
                                    java.util.function.Consumer<LeaveRequest> action) {
        return TransactionManager.inTransaction(() -> {
            LeaveRequest r = leaveRequestDao.findByIdForUpdate(requestId)
                    .orElseThrow(() -> new BusinessRuleException("İzin talebi bulunamadı."));
            action.accept(r); // Geçersizse InvalidStateTransitionException fırlatır
            leaveRequestDao.update(r);

            LeaveRequest saved = leaveRequestDao.findById(requestId).orElse(r);
            notifyObservers(new LeaveRequestEvent(eventType, saved));
            return saved;
        });
    }

    // ------------------------------------------------------------------
    // Doğrulama ve yetki
    // ------------------------------------------------------------------

    private static void validateNewRequest(LocalDate start, LocalDate end, String destination, String reason) {
        if (start == null || end == null) {
            throw new BusinessRuleException("Başlangıç ve bitiş tarihleri seçilmelidir.");
        }
        if (start.isBefore(LocalDate.now())) {
            throw new BusinessRuleException("Başlangıç tarihi geçmiş bir gün olamaz.");
        }
        if (end.isBefore(start)) {
            throw new BusinessRuleException("Bitiş tarihi başlangıç tarihinden önce olamaz.");
        }
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days > MAX_DAYS) {
            throw new BusinessRuleException("İzin süresi en fazla " + MAX_DAYS + " gün olabilir (seçilen: " + days + " gün).");
        }
        if (destination == null || destination.isBlank()) {
            throw new BusinessRuleException("Gidilecek yer yazılmalıdır.");
        }
        if (destination.trim().length() > MAX_DESTINATION_LENGTH) {
            throw new BusinessRuleException("Gidilecek yer en fazla " + MAX_DESTINATION_LENGTH + " karakter olabilir.");
        }
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("İzin gerekçesi yazılmalıdır.");
        }
        if (reason.trim().length() > MAX_TEXT_LENGTH) {
            throw new BusinessRuleException("Gerekçe en fazla " + MAX_TEXT_LENGTH + " karakter olabilir.");
        }
    }

    private static void validateNote(String note) {
        if (note != null && note.trim().length() > MAX_TEXT_LENGTH) {
            throw new BusinessRuleException("Not en fazla " + MAX_TEXT_LENGTH + " karakter olabilir.");
        }
    }

}
