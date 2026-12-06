package com.yurt.dao;

import com.yurt.config.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tüm DAO sınıflarının soyut temel sınıfı.
 * <p>
 * Alt sınıflar CRUD işlemlerini ve {@link #mapRow(ResultSet)} metodunu uygular;
 * tekrar eden JDBC kodu (parametre bağlama, sorgu çalıştırma, transaction yönetimi)
 * bu sınıftaki yardımcı metotlarda toplanır.
 *
 * @param <T> DAO'nun yönettiği model türü
 */
public abstract class BaseDao<T> {

    // ------------------------------------------------------------------
    // Alt sınıfların uygulaması gereken sözleşme
    // ------------------------------------------------------------------

    public abstract Optional<T> findById(int id);

    public abstract List<T> findAll();

    /** Kaydı ekler ve üretilen id atanmış nesneyi döndürür. */
    public abstract T insert(T entity);

    /** Kaydı günceller; en az bir satır etkilendiyse true döner. */
    public abstract boolean update(T entity);

    /** Kaydı siler; en az bir satır silindiyse true döner. */
    public abstract boolean deleteById(int id);

    /** ResultSet'in mevcut satırını model nesnesine dönüştürür. */
    protected abstract T mapRow(ResultSet rs) throws SQLException;

    // ------------------------------------------------------------------
    // Ortak yardımcı metotlar
    // ------------------------------------------------------------------

    /** Paylaşımlı bağlantıyı döndürür. Bağlantı kapatılmamalıdır. */
    protected Connection getConnection() throws SQLException {
        return DatabaseConnection.getInstance().getConnection();
    }

    /** Birden fazla satır döndüren sorguyu çalıştırır. */
    protected List<T> queryList(String sql, Object... params) {
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(mapRow(rs));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DaoException("Sorgu çalıştırılamadı: " + e.getMessage(), e);
        }
    }

    /** En fazla bir satır döndüren sorguyu çalıştırır. */
    protected Optional<T> queryOne(String sql, Object... params) {
        List<T> list = queryList(sql, params);
        if (list.size() > 1) {
            throw new DaoException("Tek kayıt beklenirken " + list.size() + " kayıt bulundu.");
        }
        return list.stream().findFirst();
    }

    /** INSERT/UPDATE/DELETE çalıştırır, etkilenen satır sayısını döndürür. */
    protected int executeUpdate(String sql, Object... params) {
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            bindParams(ps, params);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DaoException("Güncelleme çalıştırılamadı: " + e.getMessage(), e);
        }
    }

    /** INSERT çalıştırır ve AUTO_INCREMENT ile üretilen anahtarı döndürür. */
    protected int executeInsert(String sql, Object... params) {
        try (PreparedStatement ps = getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindParams(ps, params);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
                throw new DaoException("Eklenen kaydın id değeri alınamadı.");
            }
        } catch (SQLException e) {
            throw new DaoException("Kayıt eklenemedi: " + e.getMessage(), e);
        }
    }

    /** Tek bir tam sayı döndüren sorguyu (örn. COUNT) çalıştırır. */
    protected int queryInt(String sql, Object... params) {
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DaoException("Sorgu çalıştırılamadı: " + e.getMessage(), e);
        }
    }

    /**
     * Verilen işi tek bir transaction içinde çalıştırır ({@link TransactionManager}'a devreder).
     * Hata olursa tüm değişiklikler geri alınır; açık bir transaction varsa ona katılır.
     */
    protected <R> R inTransaction(TransactionManager.Work<R> work) {
        return TransactionManager.inTransaction(work);
    }

    /** Parametreleri sırasıyla PreparedStatement'a bağlar. Enum'lar name() ile yazılır. */
    protected void bindParams(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object value = params[i];
            int index = i + 1;
            if (value == null) {
                ps.setNull(index, Types.NULL);
            } else if (value instanceof Enum<?> e) {
                ps.setString(index, e.name());
            } else {
                ps.setObject(index, value); // LocalDate/LocalDateTime Connector/J tarafından desteklenir
            }
        }
    }

    /** NULL olabilen INT sütununu Integer olarak okur. */
    protected static Integer getNullableInt(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    /** NULL olabilen DATE sütununu LocalDate olarak okur. */
    protected static java.time.LocalDate getLocalDate(ResultSet rs, String column) throws SQLException {
        java.sql.Date date = rs.getDate(column);
        return date != null ? date.toLocalDate() : null;
    }

    /** NULL olabilen TIMESTAMP sütununu LocalDateTime olarak okur. */
    protected static java.time.LocalDateTime getLocalDateTime(ResultSet rs, String column) throws SQLException {
        java.sql.Timestamp ts = rs.getTimestamp(column);
        return ts != null ? ts.toLocalDateTime() : null;
    }
}
