package com.yurt.dao;

import com.yurt.config.DatabaseConnection;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Birden fazla DAO çağrısını tek bir veritabanı transaction'ı içinde çalıştırır.
 * <p>
 * Tüm DAO'lar {@link DatabaseConnection} üzerinden aynı bağlantıyı kullandığı için,
 * burada başlatılan transaction'a içerideki tüm DAO çağrıları otomatik olarak katılır.
 * İç içe çağrılarda (zaten açık bir transaction varsa) dıştaki transaction'a katılır;
 * commit/rollback yalnızca en dıştaki çağrıda yapılır.
 */
public final class TransactionManager {

    private TransactionManager() {
    }

    /** Transaction içinde çalıştırılacak iş birimi. */
    @FunctionalInterface
    public interface Work<R> {
        R execute() throws SQLException;
    }

    public static <R> R inTransaction(Work<R> work) {
        Connection conn;
        try {
            conn = DatabaseConnection.getInstance().getConnection();
        } catch (SQLException e) {
            throw new DaoException("Veritabanına bağlanılamadı: " + e.getMessage(), e);
        }

        synchronized (conn) {
            boolean outermost;
            try {
                outermost = conn.getAutoCommit();
                if (outermost) {
                    conn.setAutoCommit(false);
                }
            } catch (SQLException e) {
                throw new DaoException("Transaction başlatılamadı: " + e.getMessage(), e);
            }

            if (!outermost) {
                // Dıştaki transaction'a katıl; hata olursa dıştaki çağrı geri alır.
                try {
                    return work.execute();
                } catch (SQLException e) {
                    throw new DaoException(e.getMessage(), e);
                }
            }

            try {
                R result = work.execute();
                conn.commit();
                return result;
            } catch (RuntimeException | SQLException e) {
                rollbackQuietly(conn);
                if (e instanceof RuntimeException re) throw re; // İş kuralı hataları olduğu gibi iletilir
                throw new DaoException("İşlem geri alındı: " + e.getMessage(), e);
            } finally {
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException ignored) {
                    // Bağlantı kopmuşsa bir sonraki getConnection() çağrısında yenilenir.
                }
            }
        }
    }

    private static void rollbackQuietly(Connection conn) {
        try {
            conn.rollback();
        } catch (SQLException e) {
            System.err.println("Rollback başarısız: " + e.getMessage());
        }
    }
}
