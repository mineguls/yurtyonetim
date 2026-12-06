package com.yurt.service;

import com.yurt.dao.DormitoryDao;
import com.yurt.dao.LeaveRequestDao;
import com.yurt.dao.UserDao;
import com.yurt.model.Dormitory;
import com.yurt.model.LeaveRequest;
import com.yurt.model.LeaveStatus;

import java.time.LocalDate;
import java.util.List;

/** Personel "Genel Bakış" ekranı için özet bilgiler. */
public class DashboardService {

    /** Ekranda listelenecek en fazla bekleyen talep sayısı. */
    public static final int LATEST_PENDING_LIMIT = 5;

    /**
     * Personel özeti.
     *
     * @param capacity         "Müsait" odaların toplam yatak sayısı
     * @param occupied         aktif yerleşim sayısı
     * @param unplacedStudents hesabı aktif, yerleşimi olmayan öğrenci sayısı
     * @param pendingLeaves    bekleyen izin talebi sayısı
     * @param onLeaveToday     bugün izinli öğrenci sayısı
     * @param dormitories      bina bazında doluluk
     * @param latestPending    en yeni bekleyen talepler (en fazla {@link #LATEST_PENDING_LIMIT})
     */
    public record StaffDashboard(int capacity, int occupied, int unplacedStudents, int pendingLeaves,
                                 int onLeaveToday, List<Dormitory> dormitories, List<LeaveRequest> latestPending) {

        public int freeBeds() {
            return Math.max(0, capacity - occupied);
        }

        /** Doluluk yüzdesi (kapasite yoksa 0). */
        public int occupancyPercent() {
            return capacity == 0 ? 0 : (int) Math.round(100.0 * occupied / capacity);
        }
    }

    private final DormitoryDao dormitoryDao;
    private final LeaveRequestDao leaveRequestDao;
    private final UserDao userDao;

    public DashboardService() {
        this(new DormitoryDao(), new LeaveRequestDao(), new UserDao());
    }

    public DashboardService(DormitoryDao dormitoryDao, LeaveRequestDao leaveRequestDao, UserDao userDao) {
        this.dormitoryDao = dormitoryDao;
        this.leaveRequestDao = leaveRequestDao;
        this.userDao = userDao;
    }

    public StaffDashboard getStaffDashboard() {
        Authorization.requireStaff();
        List<Dormitory> dorms = dormitoryDao.findAll();
        List<LeaveRequest> pending = leaveRequestDao.findByStatus(LeaveStatus.PENDING);
        return new StaffDashboard(
                dorms.stream().mapToInt(Dormitory::getTotalCapacity).sum(),
                dorms.stream().mapToInt(Dormitory::getOccupancy).sum(),
                userDao.findStudentsWithoutActivePlacement().size(),
                pending.size(),
                leaveRequestDao.countOnLeave(LocalDate.now()),
                dorms,
                pending.stream().limit(LATEST_PENDING_LIMIT).toList());
    }
}
