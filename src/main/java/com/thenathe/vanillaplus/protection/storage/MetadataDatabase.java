package com.thenathe.vanillaplus.protection.storage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** One server-thread connection for metadata only. Chest contents remain vanilla world data. */
public final class MetadataDatabase implements AutoCloseable {
    private static final int SCHEMA_VERSION = 1;
    private static final int APPLICATION_ID = 0x56505348;
    public enum Table {
        CLAIMS("claims"), SHOPS("shops"), PLACEMENT_DISABLED("placement_disabled"), OWNED_BLOCKS("owned_blocks");
        private final String sql;
        Table(String sql) { this.sql = sql; }
    }
    private Connection connection;
    private Path path;

    public synchronized void open(Path file) {
        if (connection != null) throw new IllegalStateException("Metadata database is already open");
        path = file.toAbsolutePath();
        try {
            Files.createDirectories(path.getParent());
            Class.forName("org.sqlite.JDBC");
            connection = DriverManager.getConnection("jdbc:sqlite:" + path);
            try (var statement = connection.createStatement()) {
                statement.execute("PRAGMA busy_timeout=5000");
                int version = pragma("user_version");
                int application = pragma("application_id");
                if (version != 0 && version != SCHEMA_VERSION)
                    throw new SQLException("Unsupported metadata schema " + version);
                if (version == 0) {
                    try (var tables = statement.executeQuery("SELECT name FROM sqlite_master WHERE name NOT LIKE 'sqlite_%'")) {
                        if (tables.next() || application != 0) throw new SQLException("Unrecognized existing database");
                    }
                    connection.setAutoCommit(false);
                    try {
                        for (Table table : Table.values()) statement.execute("CREATE TABLE " + table.sql
                            + " (id TEXT PRIMARY KEY NOT NULL, payload TEXT NOT NULL CHECK(json_valid(payload))) WITHOUT ROWID");
                        statement.execute("PRAGMA application_id=" + APPLICATION_ID);
                        statement.execute("PRAGMA user_version=" + SCHEMA_VERSION);
                        connection.commit();
                    } catch (SQLException failure) {
                        connection.rollback();
                        throw failure;
                    } finally { connection.setAutoCommit(true); }
                } else if (application != APPLICATION_ID) throw new SQLException("Incorrect metadata application ID");
                try (var check = statement.executeQuery("PRAGMA quick_check")) {
                    if (!check.next() || !"ok".equals(check.getString(1)) || check.next())
                        throw new SQLException("Metadata integrity check failed");
                }
                // Keep the database a single file between writes, simplifying stopped-server backups.
                statement.execute("PRAGMA journal_mode=DELETE");
                statement.execute("PRAGMA synchronous=FULL");
            }
            for (Table table : Table.values()) read(table); // Missing/broken tables fail before either store publishes data.
        } catch (Exception failure) {
            if (connection != null) try { connection.close(); } catch (SQLException closeFailure) { failure.addSuppressed(closeFailure); }
            connection = null;
            throw new IllegalStateException("Cannot safely open protection and shop metadata at " + path, failure);
        }
    }

    private int pragma(String name) throws SQLException {
        try (var statement = connection.createStatement(); var result = statement.executeQuery("PRAGMA " + name)) {
            if (!result.next()) throw new SQLException("Missing database pragma " + name);
            return result.getInt(1);
        }
    }

    public synchronized Map<String, String> read(Table table) {
        requireOpen();
        Map<String, String> rows = new LinkedHashMap<>();
        try (var statement = connection.createStatement(); var result = statement.executeQuery("SELECT id,payload FROM " + table.sql + " ORDER BY id")) {
            while (result.next()) rows.put(result.getString(1), result.getString(2));
            return rows;
        } catch (SQLException failure) { throw storageFailure(failure); }
    }

    /** Change only supplied rows; all removals and replacements commit together. */
    public synchronized void change(Table table, Collection<String> removed, Map<String, String> replacements) {
        requireOpen();
        transaction(() -> write(table, removed, replacements));
    }

    /** Atomically reconcile several metadata tables, writing only added/changed/deleted records. */
    public synchronized void synchronize(Map<Table, Map<String, String>> desired) {
        requireOpen();
        transaction(() -> {
            for (var table : desired.entrySet()) {
                Map<String, String> previous = read(table.getKey());
                Map<String, String> changed = new LinkedHashMap<>();
                for (var row : table.getValue().entrySet()) {
                    if (!row.getValue().equals(previous.remove(row.getKey()))) changed.put(row.getKey(), row.getValue());
                }
                write(table.getKey(), previous.keySet(), changed);
            }
        });
    }

    private void write(Table table, Collection<String> removed, Map<String, String> replacements) throws SQLException {
        try (var delete = connection.prepareStatement("DELETE FROM " + table.sql + " WHERE id=?");
             var upsert = connection.prepareStatement("INSERT INTO " + table.sql + "(id,payload) VALUES(?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload WHERE payload<>excluded.payload")) {
            for (String id : removed) { delete.setString(1, id); delete.addBatch(); }
            delete.executeBatch();
            for (var row : replacements.entrySet()) {
                upsert.setString(1, row.getKey()); upsert.setString(2, row.getValue()); upsert.addBatch();
            }
            upsert.executeBatch();
        }
    }

    private void transaction(SqlWork work) {
        try {
            connection.setAutoCommit(false);
            try { work.run(); connection.commit(); }
            catch (Exception failure) {
                try { connection.rollback(); } catch (SQLException rollback) { failure.addSuppressed(rollback); }
                throw storageFailure(failure);
            } finally { connection.setAutoCommit(true); }
        } catch (SQLException failure) { throw storageFailure(failure); }
    }
    private IllegalStateException storageFailure(Exception failure) {
        return new IllegalStateException("Could not read or persist protection/shop metadata at " + path, failure);
    }
    private void requireOpen() {
        if (connection == null) throw new IllegalStateException("Protection/shop metadata database is not open");
    }
    public Path path() { return path; }
    @Override public synchronized void close() {
        if (connection == null) return;
        try { connection.close(); } catch (SQLException failure) { throw storageFailure(failure); }
        finally { connection = null; }
    }
    @FunctionalInterface private interface SqlWork { void run() throws SQLException; }
}
