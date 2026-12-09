package com.thenathe.vanillaplus.protection.storage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static com.thenathe.vanillaplus.protection.storage.MetadataDatabase.Table.*;

/** Real native SQLite checks, independent of a running Minecraft server. */
public final class StorageDatabaseTest {
    private static int checks;
    public static void main(String[] arguments) throws Exception {
        Path folder = Files.createTempDirectory("protection-shop-storage-test-");
        Path file = folder.resolve("metadata.sqlite");
        try (MetadataDatabase db = new MetadataDatabase()) {
            db.open(file);
            check(Files.size(file) > 0, "database file created");
            for (var table : MetadataDatabase.Table.values()) check(db.read(table).isEmpty(), "fresh table " + table);
            db.change(SHOPS, List.of(), Map.of("owner:';--", "{\"owner\":\"Alice\"}"));
            check(db.read(SHOPS).containsKey("owner:';--"), "parameters safely preserve arbitrary keys");
            db.change(SHOPS, List.of(), Map.of("second", "{\"owner\":\"Bob\"}"));
            db.change(CLAIMS, List.of(), Map.of("claim", "{\"permissions\":[\"containers\"]}"));
            db.change(PLACEMENT_DISABLED, List.of(), Map.of("uuid", "true"));
            db.change(OWNED_BLOCKS, List.of(), Map.of("dimension|1|2|3", "{\"owner\":\"Alice\"}"));
            try (var sql = DriverManager.getConnection("jdbc:sqlite:" + file); var statement = sql.createStatement()) {
                statement.execute("CREATE TABLE write_audit(event TEXT)");
                statement.execute("CREATE TRIGGER audit_update AFTER UPDATE ON shops BEGIN INSERT INTO write_audit VALUES('update'); END");
                statement.execute("CREATE TRIGGER audit_delete AFTER DELETE ON shops BEGIN INSERT INTO write_audit VALUES('delete'); END");
                statement.execute("CREATE TRIGGER audit_insert AFTER INSERT ON shops BEGIN INSERT INTO write_audit VALUES('insert'); END");
                db.synchronize(Map.of(SHOPS, db.read(SHOPS)));
                check(count(statement, "write_audit") == 0, "unchanged table produces no row writes");
                Map<String,String> next = new LinkedHashMap<>(db.read(SHOPS));
                next.put("second", "{\"owner\":\"Carol\"}");
                db.synchronize(Map.of(SHOPS, next));
                check(count(statement, "write_audit") == 1, "only changed shop row updates");
                Map<String,String> before = db.read(SHOPS);
                expectFailure(() -> db.change(SHOPS, List.of("second"), Map.of("invalid", "not json")), "invalid record rejects whole transaction");
                check(db.read(SHOPS).equals(before), "delete rolls back when following insert fails");
                check(count(statement, "write_audit") == 1, "trigger writes also roll back");
                Map<MetadataDatabase.Table,Map<String,String>> desired = new EnumMap<>(MetadataDatabase.Table.class);
                desired.put(CLAIMS, Map.of("replacement", "{}"));
                desired.put(SHOPS, Map.of("bad", "not json"));
                expectFailure(() -> db.synchronize(desired), "multi-table synchronization fails atomically");
                check(db.read(CLAIMS).containsKey("claim") && !db.read(CLAIMS).containsKey("replacement"), "earlier table restored by rollback");
                check(db.read(SHOPS).equals(before), "later table restored by rollback");
                db.change(SHOPS, List.of("second"), Map.of("second", "{\"owner\":\"Dave\"}"));
                check(db.read(SHOPS).get("second").contains("Dave"), "same transaction may remove and replace key");
            }
        }
        try (MetadataDatabase reopened = new MetadataDatabase()) {
            reopened.open(file);
            check(reopened.read(SHOPS).size() == 2, "shops survive close and reopen");
            check(reopened.read(CLAIMS).size() == 1, "claims survive reopen");
            check(reopened.read(PLACEMENT_DISABLED).get("uuid").equals("true"), "placement preferences survive reopen");
            check(reopened.read(OWNED_BLOCKS).size() == 1, "owned blocks survive reopen");
            reopened.synchronize(Map.of(SHOPS, Map.of()));
            check(reopened.read(SHOPS).isEmpty(), "explicit empty table removes previous records");
        }
        try (MetadataDatabase reopened = new MetadataDatabase()) {
            reopened.open(file);
            check(reopened.read(SHOPS).isEmpty(), "empty persisted table stays empty after reopen");
        }
        Path corrupt = folder.resolve("corrupt.sqlite");
        Files.writeString(corrupt, "This is deliberately not SQLite metadata.");
        byte[] corruptBefore = Files.readAllBytes(corrupt);
        try (MetadataDatabase db = new MetadataDatabase()) { expectFailure(() -> db.open(corrupt), "corrupt database fails closed"); }
        check(java.util.Arrays.equals(corruptBefore, Files.readAllBytes(corrupt)), "corrupt source not replaced");
        try (var sql = DriverManager.getConnection("jdbc:sqlite:" + file); var statement = sql.createStatement()) {
            statement.execute("PRAGMA user_version=999");
        }
        try (MetadataDatabase db = new MetadataDatabase()) { expectFailure(() -> db.open(file), "future schema fails closed"); }
        try (var sql = DriverManager.getConnection("jdbc:sqlite:" + file); var statement = sql.createStatement()) {
            try (var result = statement.executeQuery("PRAGMA user_version")) { check(result.next() && result.getInt(1) == 999, "future version is not rewritten"); }
            statement.execute("PRAGMA user_version=1");
            statement.execute("DROP TABLE owned_blocks");
        }
        try (MetadataDatabase db = new MetadataDatabase()) { expectFailure(() -> db.open(file), "missing authoritative table fails closed"); }
        Path unrelated = folder.resolve("unrelated.sqlite");
        try (var sql = DriverManager.getConnection("jdbc:sqlite:" + unrelated); var statement = sql.createStatement()) { statement.execute("CREATE TABLE something_else(value TEXT)"); }
        try (MetadataDatabase db = new MetadataDatabase()) { expectFailure(() -> db.open(unrelated), "unversioned existing foreign database rejected"); }
        System.out.println("StorageDatabaseTest: " + checks + " checks passed");
    }
    private static long count(java.sql.Statement statement, String table) throws Exception {
        try (var rows = statement.executeQuery("SELECT count(*) FROM " + table)) { rows.next(); return rows.getLong(1); }
    }
    private static void check(boolean valid, String description) {
        checks++;
        if (!valid) throw new AssertionError(description);
    }
    private static void expectFailure(Runnable action, String description) {
        try { action.run(); } catch (IllegalStateException expected) { check(true, description); return; }
        throw new AssertionError(description);
    }
}
