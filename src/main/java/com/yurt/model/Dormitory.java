package com.yurt.model;

/** Yurt binası. dormitories tablosuna karşılık gelir. */
public class Dormitory {

    private Integer id;
    private String name;
    private DormitoryGender gender;
    private String address;
    private int floorCount;

    // --- Sorguda hesaplanan, yalnızca okunan yardımcı alanlar ---
    private int roomCount;
    /** Müsait durumdaki odaların toplam kapasitesi. */
    private int totalCapacity;
    /** Binadaki aktif yerleşim sayısı. */
    private int occupancy;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public DormitoryGender getGender() { return gender; }
    public void setGender(DormitoryGender gender) { this.gender = gender; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public int getFloorCount() { return floorCount; }
    public void setFloorCount(int floorCount) { this.floorCount = floorCount; }

    public int getRoomCount() { return roomCount; }
    public void setRoomCount(int roomCount) { this.roomCount = roomCount; }

    public int getTotalCapacity() { return totalCapacity; }
    public void setTotalCapacity(int totalCapacity) { this.totalCapacity = totalCapacity; }

    public int getOccupancy() { return occupancy; }
    public void setOccupancy(int occupancy) { this.occupancy = occupancy; }

    /** ComboBox gibi bileşenlerde bina adı görünsün diye. */
    @Override
    public String toString() {
        return name;
    }
}
