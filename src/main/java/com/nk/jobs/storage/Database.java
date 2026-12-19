package com.nk.jobs.storage;

import com.nk.jobs.NKJobs;
import org.bukkit.configuration.file.FileConfiguration;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class Database {

    @FunctionalInterface
    public interface SqlTask {
        void run(Connection c) throws SQLException;
    }

    @FunctionalInterface
    public interface SqlSupplier<T> {
        T get(Connection c) throws SQLException;
    }

    private final NKJobs plugin;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "NKJobs-DB");
        t.setDaemon(true);
        return t;
    });
    private Connection connection;
    private boolean mysql;

    public Database(NKJobs plugin) {
        this.plugin = plugin;
    }

    public void connect() throws SQLException {
        FileConfiguration cfg = plugin.getConfig();
        mysql = cfg.getString("storage.type", "sqlite").equalsIgnoreCase("mysql");
        openConnection();
        createTables();
        plugin.getLogger().info("Database connected (" + (mysql ? "MySQL" : "SQLite") + ").");
    }

    private void openConnection() throws SQLException {
        FileConfiguration cfg = plugin.getConfig();
        if (mysql) {
            try { Class.forName("com.mysql.cj.jdbc.Driver"); } catch (ClassNotFoundException ignored) { }
            String url = "jdbc:mysql://" + cfg.getString("storage.mysql.host", "localhost")
                    + ":" + cfg.getInt("storage.mysql.port", 3306)
                    + "/" + cfg.getString("storage.mysql.database", "nkjobs")
                    + "?useSSL=false&characterEncoding=utf8";
            connection = DriverManager.getConnection(url,
                    cfg.getString("storage.mysql.username", "root"),
                    cfg.getString("storage.mysql.password", ""));
        } else {
            try { Class.forName("org.sqlite.JDBC"); } catch (ClassNotFoundException ignored) { }
            plugin.getDataFolder().mkdirs();
            File file = new File(plugin.getDataFolder(), cfg.getString("storage.sqlite-file", "nkjobs.db"));
            connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
        }
    }

    // Tinatawag lang sa DB thread, kaya safe ang iisang connection.
    private Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed() || (mysql && !connection.isValid(2))) {
            openConnection();
        }
        return connection;
    }

    private void createTables() throws SQLException {
        String autoId = mysql ? "INT AUTO_INCREMENT PRIMARY KEY" : "INTEGER PRIMARY KEY AUTOINCREMENT";
        try (Statement st = getConnection().createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS player_jobs ("
                    + "uuid VARCHAR(36) NOT NULL, job VARCHAR(32) NOT NULL, "
                    + "level INT NOT NULL DEFAULT 1, xp DOUBLE NOT NULL DEFAULT 0, "
                    + "earned DOUBLE NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (uuid, job))");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS job_stats ("
                    + "uuid VARCHAR(36) NOT NULL, job VARCHAR(32) NOT NULL, "
                    + "stat VARCHAR(64) NOT NULL, stat_value BIGINT NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (uuid, job, stat))");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS quest_progress ("
                    + "uuid VARCHAR(36) NOT NULL, quest_id VARCHAR(64) NOT NULL, "
                    + "progress INT NOT NULL DEFAULT 0, completed INT NOT NULL DEFAULT 0, "
                    + "claimed INT NOT NULL DEFAULT 0, expires BIGINT NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (uuid, quest_id))");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS discoveries ("
                    + "uuid VARCHAR(36) NOT NULL, kind VARCHAR(16) NOT NULL, "
                    + "key_name VARCHAR(128) NOT NULL, found_at BIGINT NOT NULL, "
                    + "PRIMARY KEY (uuid, kind, key_name))");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS audit_log ("
                    + "id " + autoId + ", ts BIGINT NOT NULL, actor VARCHAR(64) NOT NULL, "
                    + "action VARCHAR(64) NOT NULL, target VARCHAR(64), details VARCHAR(255))");
        }
    }

    public CompletableFuture<Void> runAsync(SqlTask task) {
        return CompletableFuture.runAsync(() -> {
            try {
                task.run(getConnection());
            } catch (SQLException e) {
                plugin.getLogger().severe("Database error: " + e.getMessage());
            }
        }, executor);
    }

    public <T> CompletableFuture<T> supplyAsync(SqlSupplier<T> task, T fallback) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return task.get(getConnection());
            } catch (SQLException e) {
                plugin.getLogger().severe("Database error: " + e.getMessage());
                return fallback;
            }
        }, executor);
    }

    public void audit(String actor, String action, String target, String details) {
        runAsync(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO audit_log (ts, actor, action, target, details) VALUES (?,?,?,?,?)")) {
                ps.setLong(1, System.currentTimeMillis());
                ps.setString(2, actor);
                ps.setString(3, action);
                ps.setString(4, target);
                ps.setString(5, details);
                ps.executeUpdate();
            }
        });
    }

    public void close() {
        executor.shutdown();
        try {
            executor.awaitTermination(10, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        try {
            if (connection != null && !connection.isClosed()) connection.close();
        } catch (SQLException ignored) { }
    }
}
