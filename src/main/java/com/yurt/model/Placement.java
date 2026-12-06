package com.yurt.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Öğrencinin bir odaya yerleşim kaydı. placements tablosuna karşılık gelir.
 * studentName, studentNo, dormitoryName ve roomNumber alanları ekranda göstermek için
 * JOIN ile okunan yardımcı bilgilerdir.
 */
public class Placement {

    private Integer id;
    private int studentId;
    private int roomId;
    private LocalDate startDate;
    private LocalDate endDate;
    private PlacementStatus status = PlacementStatus.ACTIVE;
    private Integer createdBy;
    private LocalDateTime createdAt;

    // --- JOIN ile gelen yardımcı alanlar ---
    private String studentName;
    private String studentNo;
    private String dormitoryName;
    private String roomNumber;

    public boolean isActive() {
        return status == PlacementStatus.ACTIVE;
    }

    /** Örn. "Lale Kız Yurdu - 101". */
    public String getRoomLabel() {
        return dormitoryName + " - " + roomNumber;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public int getStudentId() { return studentId; }
    public void setStudentId(int studentId) { this.studentId = studentId; }

    public int getRoomId() { return roomId; }
    public void setRoomId(int roomId) { this.roomId = roomId; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public PlacementStatus getStatus() { return status; }
    public void setStatus(PlacementStatus status) { this.status = status; }

    public Integer getCreatedBy() { return createdBy; }
    public void setCreatedBy(Integer createdBy) { this.createdBy = createdBy; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getStudentNo() { return studentNo; }
    public void setStudentNo(String studentNo) { this.studentNo = studentNo; }

    public String getDormitoryName() { return dormitoryName; }
    public void setDormitoryName(String dormitoryName) { this.dormitoryName = dormitoryName; }

    public String getRoomNumber() { return roomNumber; }
    public void setRoomNumber(String roomNumber) { this.roomNumber = roomNumber; }
}
