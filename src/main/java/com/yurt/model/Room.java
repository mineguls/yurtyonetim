package com.yurt.model;

/**
 * Yurt odası. rooms tablosuna karşılık gelir.
 * dormitoryName, dormitoryGender ve occupancy alanları sorguda hesaplanan,
 * yalnızca okunan (veritabanına yazılmayan) yardımcı bilgilerdir.
 */
public class Room {

    private Integer id;
    private int dormitoryId;
    private String roomNumber;
    private int floor;
    private int capacity;
    private RoomStatus status = RoomStatus.AVAILABLE;
    /** Serbest metin özellikler (örn. "Balkonlu, Banyolu"); yoksa null. */
    private String features;

    // --- Sorgudan gelen yardımcı alanlar ---
    private String dormitoryName;
    private DormitoryGender dormitoryGender;
    /** Odadaki aktif yerleşim sayısı. */
    private int occupancy;

    /** Boş yatak sayısı. */
    public int getFreeBeds() {
        return Math.max(0, capacity - occupancy);
    }

    public boolean isFull() {
        return occupancy >= capacity;
    }

    /** Örn. "Lale Kız Yurdu - 101". */
    public String getLabel() {
        return (dormitoryName != null ? dormitoryName + " - " : "") + roomNumber;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public int getDormitoryId() { return dormitoryId; }
    public void setDormitoryId(int dormitoryId) { this.dormitoryId = dormitoryId; }

    public String getRoomNumber() { return roomNumber; }
    public void setRoomNumber(String roomNumber) { this.roomNumber = roomNumber; }

    public int getFloor() { return floor; }
    public void setFloor(int floor) { this.floor = floor; }

    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }

    public RoomStatus getStatus() { return status; }
    public void setStatus(RoomStatus status) { this.status = status; }

    public String getFeatures() { return features; }
    public void setFeatures(String features) { this.features = features; }

    public String getDormitoryName() { return dormitoryName; }
    public void setDormitoryName(String dormitoryName) { this.dormitoryName = dormitoryName; }

    public DormitoryGender getDormitoryGender() { return dormitoryGender; }
    public void setDormitoryGender(DormitoryGender dormitoryGender) { this.dormitoryGender = dormitoryGender; }

    public int getOccupancy() { return occupancy; }
    public void setOccupancy(int occupancy) { this.occupancy = occupancy; }

    @Override
    public String toString() {
        return getLabel() + "  (" + occupancy + "/" + capacity + ")";
    }
}
