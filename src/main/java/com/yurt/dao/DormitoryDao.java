package com.yurt.dao;

import com.yurt.model.Dormitory;
import com.yurt.model.DormitoryGender;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Yurt binaları için DAO. Her bina oda sayısı, kapasite ve doluluk bilgisiyle birlikte okunur. */
public class DormitoryDao extends BaseDao<Dormitory> {

    private static final String SELECT_BASE = """
            SELECT d.id, d.name, d.gender, d.address, d.floor_count,
                   (SELECT COUNT(*) FROM rooms r WHERE r.dormitory_id = d.id) AS room_count,
                   (SELECT COALESCE(SUM(r.capacity), 0) FROM rooms r
                     WHERE r.dormitory_id = d.id AND r.status = 'AVAILABLE') AS total_capacity,
                   (SELECT COUNT(*) FROM placements p JOIN rooms r ON r.id = p.room_id
                     WHERE r.dormitory_id = d.id AND p.status = 'ACTIVE') AS occupancy
            FROM dormitories d
            """;

    @Override
    public Optional<Dormitory> findById(int id) {
        return queryOne(SELECT_BASE + " WHERE d.id = ?", id);
    }

    /** Binayı okur ve transaction sonuna kadar kilitler (eşzamanlı düzenlemeleri sıraya sokar). */
    public Optional<Dormitory> findByIdForUpdate(int id) {
        return queryOne(SELECT_BASE + " WHERE d.id = ? FOR UPDATE OF d", id);
    }

    @Override
    public List<Dormitory> findAll() {
        return queryList(SELECT_BASE + " ORDER BY d.name");
    }

    @Override
    public Dormitory insert(Dormitory d) {
        int id = executeInsert("INSERT INTO dormitories (name, gender, address, floor_count) VALUES (?, ?, ?, ?)",
                d.getName(), d.getGender(), d.getAddress(), d.getFloorCount());
        d.setId(id);
        return d;
    }

    @Override
    public boolean update(Dormitory d) {
        return executeUpdate("UPDATE dormitories SET name = ?, gender = ?, address = ?, floor_count = ? WHERE id = ?",
                d.getName(), d.getGender(), d.getAddress(), d.getFloorCount(), d.getId()) > 0;
    }

    /** Odası olan bina FK (RESTRICT) nedeniyle silinemez. */
    @Override
    public boolean deleteById(int id) {
        return executeUpdate("DELETE FROM dormitories WHERE id = ?", id) > 0;
    }

    @Override
    protected Dormitory mapRow(ResultSet rs) throws SQLException {
        Dormitory d = new Dormitory();
        d.setId(rs.getInt("id"));
        d.setName(rs.getString("name"));
        d.setGender(DormitoryGender.valueOf(rs.getString("gender")));
        d.setAddress(rs.getString("address"));
        d.setFloorCount(rs.getInt("floor_count"));
        d.setRoomCount(rs.getInt("room_count"));
        d.setTotalCapacity(rs.getInt("total_capacity"));
        d.setOccupancy(rs.getInt("occupancy"));
        return d;
    }
}
