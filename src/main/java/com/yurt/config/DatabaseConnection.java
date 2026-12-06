package com.yurt.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Veritabanı bağlantısını yöneten Singleton sınıf.
 * <p>
 * Uygulama boyunca tek bir örnek bulunur ve tek bir JDBC bağlantısı paylaşılır.
 * Bağlantı bilgileri {@code config.properties} dosyasından okunur:
 * önce çalışma dizinine, bulunamazsa classpath köküne bakılır.
 * {@code yurt.config} sistem özelliği verilmişse yalnızca o dosya kullanılır
 * (testler bu sayede ayrı bir test veritabanına bağlanır).
 */
public final class DatabaseConnection {

    private static final String CONFIG_FILE = "config.properties";

    /** Ayar dosyasının yolunu dışarıdan vermek için sistem özelliği (ör. -Dyurt.config=config.test.properties). */
    public static final String CONFIG_PROPERTY = "yurt.config";
    private static final int VALIDATION_TIMEOUT_SECONDS = 2;

    /** volatile: çift kontrollü kilitlemede yarım oluşturulmuş nesnenin görülmesini engeller. */
    private static volatile DatabaseConnection instance;

    private final String url;
    private final String username;
    private final String password;

    private Connection connection;

    /** Dışarıdan örnek oluşturulmasını engelleyen gizli yapıcı. */
    private DatabaseConnection() {
        Properties props = loadProperties();
        this.url = require(props, "db.url");
        this.username = require(props, "db.username");
        this.password = props.getProperty("db.password", "");
    }

    /** Tekil örneği döndürür (thread-safe, tembel oluşturma). */
    public static DatabaseConnection getInstance() {
        DatabaseConnection result = instance;
        if (result == null) {
            synchronized (DatabaseConnection.class) {
                result = instance;
                if (result == null) {
                    instance = result = new DatabaseConnection();
                }
            }
        }
        return result;
    }

    /**
     * Açık ve geçerli bir bağlantı döndürür; bağlantı yoksa veya kopmuşsa yeniden açar.
     * Not: Bu bağlantı paylaşımlıdır, çağıran taraf kapatmamalıdır.
     */
    public synchronized Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed() || !connection.isValid(VALIDATION_TIMEOUT_SECONDS)) {
            connection = DriverManager.getConnection(url, username, password);
        }
        return connection;
    }

    /** Uygulama kapanırken bağlantıyı kapatır. */
    public synchronized void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                System.err.println("Veritabanı bağlantısı kapatılamadı: " + e.getMessage());
            } finally {
                connection = null;
            }
        }
    }

    private static Properties loadProperties() {
        Properties props = new Properties();
        String override = System.getProperty(CONFIG_PROPERTY);
        if (override != null && !override.isBlank()) {
            Path path = Path.of(override);
            try (InputStream in = Files.newInputStream(path)) {
                props.load(in);
                return props;
            } catch (IOException e) {
                throw new IllegalStateException("Ayar dosyası okunamadı: " + path.toAbsolutePath(), e);
            }
        }
        Path external = Path.of(CONFIG_FILE);
        try {
            if (Files.exists(external)) {
                try (InputStream in = Files.newInputStream(external)) {
                    props.load(in);
                    return props;
                }
            }
            try (InputStream in = DatabaseConnection.class.getClassLoader().getResourceAsStream(CONFIG_FILE)) {
                if (in == null) {
                    throw new IllegalStateException(
                            "'" + CONFIG_FILE + "' bulunamadı. 'config.properties.example' dosyasını "
                                    + "proje köküne 'config.properties' adıyla kopyalayıp düzenleyin.");
                }
                props.load(in);
                return props;
            }
        } catch (IOException e) {
            throw new IllegalStateException("'" + CONFIG_FILE + "' okunamadı: " + e.getMessage(), e);
        }
    }

    private static String require(Properties props, String key) {
        String value = props.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("'" + CONFIG_FILE + "' içinde '" + key + "' tanımlı değil.");
        }
        return value.trim();
    }
}
