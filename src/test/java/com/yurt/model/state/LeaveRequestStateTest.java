package com.yurt.model.state;

import com.yurt.model.LeaveRequest;
import com.yurt.model.LeaveStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** State deseni: izin talebinin durum geçişleri (veritabanı gerektirmez). */
@DisplayName("İzin talebi durum geçişleri (State deseni)")
class LeaveRequestStateTest {

    private static final int STAFF_ID = 1;

    private static LeaveRequest request(LeaveStatus status, LocalDate start) {
        LeaveRequest r = new LeaveRequest();
        r.setStatus(status);
        r.setStartDate(start);
        r.setEndDate(start.plusDays(2));
        return r;
    }

    private static LeaveRequest request(LeaveStatus status) {
        return request(status, LocalDate.now().plusDays(10));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(LeaveStatus.class)
    @DisplayName("Her durum kodu kendi durum nesnesine eşlenir")
    void stateMatchesStatus(LeaveStatus status) {
        assertEquals(status, LeaveRequestState.of(status).getStatus());
    }

    @Nested
    @DisplayName("Beklemede")
    class Pending {

        @Test
        @DisplayName("Onaylanınca onaylayan, not ve tarih kaydedilir")
        void approve() {
            LeaveRequest r = request(LeaveStatus.PENDING);
            r.approve(STAFF_ID, "İyi yolculuklar");

            assertEquals(LeaveStatus.APPROVED, r.getStatus());
            assertEquals(STAFF_ID, r.getReviewedBy());
            assertEquals("İyi yolculuklar", r.getReviewNote());
            assertNotNull(r.getReviewedAt());
        }

        @Test
        @DisplayName("Reddedilebilir")
        void reject() {
            LeaveRequest r = request(LeaveStatus.PENDING);
            r.reject(STAFF_ID, "Sınav haftası");

            assertEquals(LeaveStatus.REJECTED, r.getStatus());
            assertEquals("Sınav haftası", r.getReviewNote());
        }

        @Test
        @DisplayName("Öğrenci iptal edebilir")
        void cancel() {
            LeaveRequest r = request(LeaveStatus.PENDING);
            assertTrue(r.canCancel());
            r.cancel();
            assertEquals(LeaveStatus.CANCELLED, r.getStatus());
        }
    }

    @Nested
    @DisplayName("Onaylandı")
    class Approved {

        @Test
        @DisplayName("Tekrar onaylanamaz veya reddedilemez")
        void cannotReview() {
            LeaveRequest r = request(LeaveStatus.APPROVED);
            assertFalse(r.canApprove());
            assertFalse(r.canReject());
            assertThrows(InvalidStateTransitionException.class, () -> r.approve(STAFF_ID, null));
            assertThrows(InvalidStateTransitionException.class, () -> r.reject(STAFF_ID, "x"));
            assertEquals(LeaveStatus.APPROVED, r.getStatus());
        }

        @Test
        @DisplayName("Henüz başlamamışsa iptal edilebilir")
        void cancelFuture() {
            LeaveRequest r = request(LeaveStatus.APPROVED, LocalDate.now().plusDays(1));
            assertTrue(r.canCancel());
            r.cancel();
            assertEquals(LeaveStatus.CANCELLED, r.getStatus());
        }

        @Test
        @DisplayName("Bugün başlayan veya geçmiş izin iptal edilemez")
        void cannotCancelStarted() {
            for (LocalDate start : new LocalDate[]{LocalDate.now(), LocalDate.now().minusDays(5)}) {
                LeaveRequest r = request(LeaveStatus.APPROVED, start);
                assertFalse(r.canCancel());
                InvalidStateTransitionException e = assertThrows(InvalidStateTransitionException.class, r::cancel);
                assertEquals("Başlamış veya geçmiş bir izin iptal edilemez.", e.getMessage());
                assertEquals(LeaveStatus.APPROVED, r.getStatus());
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = LeaveStatus.class, names = {"REJECTED", "CANCELLED"})
    @DisplayName("Reddedildi / İptal Edildi son durumlardır: hiçbir geçiş yapılamaz")
    void terminalStates(LeaveStatus status) {
        LeaveRequest r = request(status);
        assertFalse(r.canApprove());
        assertFalse(r.canReject());
        assertFalse(r.canCancel());
        InvalidStateTransitionException e =
                assertThrows(InvalidStateTransitionException.class, () -> r.approve(STAFF_ID, null));
        assertTrue(e.getMessage().contains(status.getDisplayName()), e.getMessage());
        assertThrows(InvalidStateTransitionException.class, () -> r.reject(STAFF_ID, "x"));
        assertThrows(InvalidStateTransitionException.class, r::cancel);
        assertEquals(status, r.getStatus());
    }
}
