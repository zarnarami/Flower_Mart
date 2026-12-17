package database;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Manages JDBC connections to the MySQL flower_mart_db database.
 * Loads credentials from environment variables or System/config/db.properties
 * so sensitive settings stay outside publicly accessible frontend folders.
 */
public class DatabaseConnection {

    private final String dbUrl;
    private final String serverUrl;
    private final String dbUser;
    private final String dbPassword;
    private final boolean driverLoaded;
    private volatile String lastErrorMessage = "";

    public DatabaseConnection() {
        Properties props = loadProperties();

        this.dbUrl = firstNonEmpty(
            System.getenv("FLOWERMART_DB_URL"),
            props.getProperty("db.url"),
            "jdbc:mysql://localhost:3306/flower_mart_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata"
        );
        this.serverUrl = firstNonEmpty(
            System.getenv("FLOWERMART_DB_SERVER_URL"),
            props.getProperty("db.serverUrl"),
            "jdbc:mysql://localhost:3306/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata"
        );
        this.dbUser = firstNonEmpty(
            System.getenv("FLOWERMART_DB_USER"),
            props.getProperty("db.user"),
            "root"
        );
        String envPass = System.getenv("FLOWERMART_DB_PASSWORD");
        this.dbPassword = envPass != null ? envPass : props.getProperty("db.password", "");

        boolean loaded = false;
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            loaded = true;
        } catch (ClassNotFoundException ex) {
            this.lastErrorMessage = "MySQL JDBC Driver (mysql-connector-j) not found on classpath: " + ex.getMessage();
        }
        this.driverLoaded = loaded;
    }

    /** Load properties safely from System/config/db.properties regardless of working directory. */
    private Properties loadProperties() {
        Properties props = new Properties();
        String[] candidatePaths = new String[] {
            "System/config/db.properties",
            "../System/config/db.properties",
            "config/db.properties"
        };
        for (String path : candidatePaths) {
            File file = new File(path);
            if (file.exists() && file.isFile()) {
                try (FileInputStream fis = new FileInputStream(file)) {
                    props.load(fis);
                    break;
                } catch (IOException ex) {
                    this.lastErrorMessage = "Unable to read db.properties: " + ex.getMessage();
                }
            }
        }
        return props;
    }

    private String firstNonEmpty(String a, String b, String fallback) {
        if (a != null && !a.trim().isEmpty()) return a.trim();
        if (b != null && !b.trim().isEmpty()) return b.trim();
        return fallback;
    }

    /** Check whether the MySQL JDBC driver JAR is loaded on the classpath. */
    public boolean isDriverLoaded() {
        return driverLoaded;
    }

    /** Open a JDBC connection to flower_mart_db. */
    public Connection getConnection() throws SQLException {
        if (!driverLoaded) {
            throw new SQLException(lastErrorMessage);
        }
        try {
            Connection conn = DriverManager.getConnection(dbUrl, dbUser, dbPassword);
            this.lastErrorMessage = "";
            return conn;
        } catch (SQLException ex) {
            this.lastErrorMessage = ex.getMessage();
            throw ex;
        }
    }

    /** Open a server-level connection (without database selected) for initial schema creation. */
    public Connection getServerConnection() throws SQLException {
        if (!driverLoaded) {
            throw new SQLException(lastErrorMessage);
        }
        try {
            Connection conn = DriverManager.getConnection(serverUrl, dbUser, dbPassword);
            this.lastErrorMessage = "";
            return conn;
        } catch (SQLException ex) {
            this.lastErrorMessage = ex.getMessage();
            throw ex;
        }
    }

    /** Test whether a live MySQL connection succeeds right now. */
    public boolean testConnection() {
        if (!driverLoaded) {
            return false;
        }
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (SQLException ex) {
            this.lastErrorMessage = ex.getMessage();
            return false;
        }
    }

    public String getDbUrl() {
        return dbUrl;
    }

    public String getDbUser() {
        return dbUser;
    }

    public String getLastErrorMessage() {
        return lastErrorMessage;
    }
}
