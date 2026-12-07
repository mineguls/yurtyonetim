package com.yurt.dao;

import com.yurt.model.DormitoryGender;
import com.yurt.model.Room;
import com.yurt.model.RoomStatus;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Odalar için DAO. Her oda bina bilgisi ve anlık doluluk sayısıyla birlikte okunur. */
public class RoomDao extends BaseDao<Room> {

    private static final String SELECT_BASE = """
            SELECT r.id, r.dormitory_id, r.room_number, r.floor, r.capacity, r.status, r.features,
                   d.name AS dormitory_name, d.gender AS dormitory_gender,
                   (SELECT COUNT(*) FROM placements p
                     WHERE p.room_id = r.id AND p.status = 'ACTIVE') AS occupancy
            FROM rooms r
            JOIN dormitories d ON d.id = r.dormitory_id
            """;

    private static final String ORDER = " ORDER BY d.name, r.floor, r.room_number";

    @Override
    public Optional<Room> findById(int id) {
        return queryOne(SELECT_BASE + " WHERE r.id = ?", id);
    }

    /**
     * Odayı okur ve transaction sonuna kadar satırı kilitler (SELECT ... FOR UPDATE).
     * Aynı odaya eşzamanlı yerleştirmelerde kapasitenin aşılmasını önler.
     * Yalnızca transaction içinde anlamlıdır.
     */
    public Optional<Room> findByIdForUpdate(int id) {
        return queryOne(SELECT_BASE + " WHERE r.id = ? FOR UPDATE OF r", id);
    }

    @Override
    public List<Room> findAll() {
        return queryList(SELECT_BASE + ORDER);
    }

    public List<Room> findByDormitory(int dormitoryId) {
        return queryList(SELECT_BASE + " WHERE r.dormitory_id = ?" + ORDER, dormitoryId);
    }

    @Override
    public Room insert(Room r) {
        int id = executeInsert("""
                INSERT INTO rooms (dormitory_id, room_number, floor, capacity, status, features)
                VALUES (?, ?, ?, ?, ?, ?)
                """, r.getDormitoryId(), r.getRoomNumber(), r.getFloor(), r.getCapacity(), r.getStatus(), r.getFeatures());
        r.setId(id);
        return r;
    }

    @Override
    public boolean update(Room r) {
        return executeUpdate("""
                UPDATE rooms SET dormitory_id = ?, room_number = ?, floor = ?, capacity = ?, status = ?, features = ?
                WHERE id = ?
                """, r.getDormitoryId(), r.getRoomNumber(), r.getFloor(), r.getCapacity(), r.getStatus(),
                r.getFeatures(), r.getId()) > 0;
    }

    /** Binadaki en yüksek oda katı (oda yoksa 0); bina kat sayısı azaltılırken kontrol için. */
    public int maxFloorInDormitory(int dormitoryId) {
        return queryInt("SELECT COALESCE(MAX(floor), 0) FROM rooms WHERE dormitory_id = ?", dormitoryId);
    }

    public boolean updateStatus(int roomId, RoomStatus status) {
        return executeUpdate("UPDATE rooms SET status = ? WHERE id = ?", status, roomId) > 0;
    }

    /** Yerleşim kaydı olan oda FK (RESTRICT) nedeniyle silinemez. */
    @Override
    public boolean deleteById(int id) {
        return executeUpdate("DELETE FROM rooms WHERE id = ?", id) > 0;
    }

    @Override
    protected Room mapRow(ResultSet rs) throws SQLException {
        Room r = new Room();
        r.setId(rs.getInt("id"));
        r.setDormitoryId(rs.getInt("dormitory_id"));
        r.setRoomNumber(rs.getString("room_number"));
        r.setFloor(rs.getInt("floor"));
        r.setCapacity(rs.getInt("capacity"));
        r.setStatus(RoomStatus.valueOf(rs.getString("status")));
        r.setFeatures(rs.getString("features"));
        r.setDormitoryName(rs.getString("dormitory_name"));
        r.setDormitoryGender(DormitoryGender.valueOf(rs.getString("dormitory_gender")));
        r.setOccupancy(rs.getInt("occupancy"));
        return r;
    }
}
