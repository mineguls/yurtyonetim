package com.yurt.support;

import com.yurt.config.DatabaseConnection;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Test veritabanını hazırlayan yardımcı sınıf.
 * <p>
 * Her çağrıda {@code db/schema.sql} ve {@code db/seed.sql} dosyaları okunur, içlerindeki
 * {@code yurt_db} adı test veritabanının adıyla değiştirilir ve çalıştırılır. Böylece testler
 * uygulamanın gerçek şemasıyla, ama ayrı bir veritabanında çalışır.
 * <p>
 * <b>Güvenlik:</b> Veritabanı adı {@code _test} ile bitmiyorsa hiçbir işlem yapılmaz;
 * gerçek {@code yurt_db} verilerinin silinmesi bu kontrolle engellenir.
 */
public final class TestDatabase {

    /** IntelliJ gibi Maven dışından çalıştırmalar için varsayılan test ayar dosyası. */
    private static final String DEFAULT_CONFIG = "config.test.properties";
    private static final Pattern DB_NAME = Pattern.compile("^(jdbc:mysql://[^/]+/)([^?]+)(.*)$");

    private static Settings settings;

    private TestDatabase() {
    }

    /** Test ayar dosyası var mı? (Yoksa veritabanı testleri atlanır.) */
    public static boolean isConfigured() {
        return Files.exists(configPath());
    }

    /** Test veritabanını şema + örnek veriyle sıfırdan kurar. */
    public static void reset() {
        Settings s = settings();
        // Paylaşılan bağlantı silinecek veritabanını kullanıyor olabilir: önce kapat
        DatabaseConnection.getInstance().close();

        String script = read("db/schema.sql") + "\n" + read("db/seed.sql");
        script = script.replaceAll("\\byurt_db\\b", s.databaseName());

        try (Connection c = DriverManager.getConnection(s.serverUrl(), s.username(), s.password());
             Statement st = c.createStatement()) {
            // Çoklu sorgu modunda her ifadenin sonucu okunur; hata varsa burada fırlar
            boolean hasResult = st.execute(script);
            while (hasResult || st.getUpdateCount() != -1) {
                hasResult = st.getMoreResults();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Test veritabanı kurulamadı: " + e.getMessage(), e);
        }
        verifyApplicationUsesTestDatabase(s);
    }

    /** Uygulamanın paylaşılan bağlantısının gerçekten test veritabanına gittiğini doğrular. */
    private static void verifyApplicationUsesTestDatabase(Settings s) {
        try {
            String catalog = DatabaseConnection.getInstance().getConnection().getCatalog();
            if (!s.databaseName().equals(catalog)) {
                throw new IllegalStateException("Uygulama test veritabanı yerine '" + catalog
                        + "' veritabanına bağlanıyor. '-D" + DatabaseConnection.CONFIG_PROPERTY
                        + "' ayarını kontrol edin.");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Test veritabanına bağlanılamadı: " + e.getMessage(), e);
        }
    }

    private static synchronized Settings settings() {
        if (settings == null) {
            Path path = configPath();
            // DatabaseConnection da aynı dosyayı kullansın
            System.setProperty(DatabaseConnection.CONFIG_PROPERTY, path.toString());

            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(path)) {
                p.load(in);
            } catch (IOException e) {
                throw new IllegalStateException("Test ayar dosyası okunamadı: " + path.toAbsolutePath(), e);
            }
            String url = p.getProperty("db.url", "").trim();
            Matcher m = DB_NAME.matcher(url);
            if (!m.matches()) {
                throw new IllegalStateException("db.url beklenen biçimde değil: " + url);
            }
            String dbName = m.group(2);
            if (!dbName.endsWith("_test")) {
                throw new IllegalStateException("Güvenlik: testler yalnızca adı '_test' ile biten bir veritabanında "
                        + "çalışır (her testte veritabanı silinir). Şu anki ad: '" + dbName + "'");
            }
            String query = m.group(3);
            String serverUrl = m.group(1) + (query.isEmpty() ? "?" : query + "&") + "allowMultiQueries=true";
            settings = new Settings(serverUrl, dbName, p.getProperty("db.username", "root").trim(),
                    p.getProperty("db.password", ""));
        }
        return settings;
    }

    private static Path configPath() {
        String configured = System.getProperty(DatabaseConnection.CONFIG_PROPERTY);
        return Path.of(configured != null && !configured.isBlank() ? configured : DEFAULT_CONFIG);
    }

    private static String read(String file) {
        try {
            return Files.readString(Path.of(file));
        } catch (IOException e) {
            throw new IllegalStateException("'" + file + "' okunamadı (testler proje kökünden çalıştırılmalı).", e);
        }
    }

    private record Settings(String serverUrl, String databaseName, String username, String password) {
    }
}
