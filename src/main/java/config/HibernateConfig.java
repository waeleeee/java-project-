package config;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Builds the EntityManagerFactory. Database credentials are never stored in source:
 * they come from environment variables MAINTENIX_DB_URL / MAINTENIX_DB_USER / MAINTENIX_DB_PASSWORD,
 * or from an optional classpath file db.properties (git-ignored, see db.properties.example).
 */
public final class HibernateConfig {
    private static volatile EntityManagerFactory factory;

    private HibernateConfig() {
    }

    private static String setting(String envName, String propName, Properties file, String def) {
        String v = System.getenv(envName);
        if (v == null || v.isBlank()) {
            v = file.getProperty(propName);
        }
        return (v == null || v.isBlank()) ? def : v;
    }

    private static synchronized EntityManagerFactory factory() {
        if (factory == null) {
            Properties file = new Properties();
            try (InputStream in = HibernateConfig.class.getClassLoader().getResourceAsStream("db.properties")) {
                if (in != null) {
                    file.load(in);
                }
            } catch (java.io.IOException e) {
                throw new IllegalStateException("Cannot read db.properties", e);
            }
            String password = setting("MAINTENIX_DB_PASSWORD", "db.password", file, null);
            if (password == null) {
                throw new IllegalStateException(
                        "Database password not configured. Set MAINTENIX_DB_PASSWORD (see docs/INSTALLATION_GUIDE.md).");
            }
            Map<String, Object> props = new HashMap<>();
            props.put("jakarta.persistence.jdbc.url",
                    setting("MAINTENIX_DB_URL", "db.url", file, "jdbc:postgresql://localhost:5432/maintenix"));
            props.put("jakarta.persistence.jdbc.user", setting("MAINTENIX_DB_USER", "db.user", file, "postgres"));
            props.put("jakarta.persistence.jdbc.password", password);
            factory = Persistence.createEntityManagerFactory("maintenixPU", props);
        }
        return factory;
    }

    public static EntityManager createEntityManager() {
        return factory().createEntityManager();
    }

    public static synchronized void shutdown() {
        if (factory != null && factory.isOpen()) {
            factory.close();
        }
        factory = null;
    }
}
