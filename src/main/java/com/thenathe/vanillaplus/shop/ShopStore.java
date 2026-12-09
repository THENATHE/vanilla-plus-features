package com.thenathe.vanillaplus.shop;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.server.MinecraftServer;
import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import com.thenathe.vanillaplus.protection.storage.MetadataDatabase;
import java.nio.file.*;
import java.util.*;

/** Immediate atomic metadata persistence; corrupt ownership data must never silently unlock chests. */
public final class ShopStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Map<String, ShopRecord> records = new LinkedHashMap<>();
    private final Map<String, Set<ShopRecord>> index = new HashMap<>();
    private Path path;
    private static String key(String dim, long pos) { return dim + ":" + pos; }
    public void load(MinecraftServer server) {
        clear();
        path = ProtectionAndShops.DATABASE.path();
        try {
            for (var row : ProtectionAndShops.DATABASE.read(MetadataDatabase.Table.SHOPS).entrySet()) {
                ShopRecord record = GSON.fromJson(row.getValue(), ShopRecord.class);
                validate(record);
                if (!row.getKey().equals(key(record.dimension, record.sign))) throw new IllegalStateException("Mismatched shop record key");
                records.put(row.getKey(), record);
            }
            rebuild();
            ShopClusters.clear();
            for (var level : server.getAllLevels()) ShopClusters.changed(level, net.minecraft.core.BlockPos.ZERO);
        } catch (Exception failure) {
            records.clear(); index.clear(); path = null;
            throw new IllegalStateException("Cannot safely load shop locks from " + ProtectionAndShops.DATABASE.path(), failure);
        }
    }
    private static void validate(ShopRecord record) {
        if (record == null || record.owner == null || record.ownerName == null || record.dimension == null
            || record.ownerName.isBlank() || record.dimension.isBlank() || record.mode == null
            || record.chests == null || record.clusterChests == null || record.supports == null || record.members == null
            || record.chests.stream().anyMatch(Objects::isNull) || record.clusterChests.stream().anyMatch(Objects::isNull)
            || record.supports.stream().anyMatch(Objects::isNull) || record.members.stream().anyMatch(Objects::isNull)
            || record.chests.size() > 2 || record.clusterChests.size() > ShopClusters.MAX_CHESTS
            || (record.allChests && (!record.locked || record.chest == null || record.clusterChests.isEmpty()))
            || (!record.allChests && !record.clusterChests.isEmpty())
            || (!record.locked && record.mode() != ShopSignMode.DONATE && (record.goods == null || record.price == null || record.goodsCount < 1 || record.priceCount < 1)))
            throw new IllegalStateException("Invalid shop ownership record");
    }
    // While shops are switched off these find nothing, which leaves every shop and lock inert with its record kept.
    public ShopRecord at(String dim, long pos) { return ProtectionAndShops.shopsEnabled() ? records.get(key(dim, pos)) : null; }
    public Set<ShopRecord> protecting(String dim, long pos) {
        return ProtectionAndShops.shopsEnabled() ? Set.copyOf(index.getOrDefault(key(dim, pos), Set.of())) : Set.of();
    }
    public Collection<ShopRecord> all() { return List.copyOf(records.values()); }
    public void put(ShopRecord record) { reconcile(List.of(), List.of(record)); }
    public void remove(ShopRecord record) { removeAll(List.of(record)); }
    public void removeAll(Collection<ShopRecord> removed) { reconcile(removed, List.of()); }
    /** Publish related removals/re-anchored records in one atomic metadata write. */
    public void reconcile(Collection<ShopRecord> removed, Collection<ShopRecord> replacements) {
        if (path == null) throw new IllegalStateException("Shop storage is not initialized");
        Map<String, String> writes = new LinkedHashMap<>();
        List<String> deletes = new ArrayList<>();
        for (ShopRecord record : removed) deletes.add(key(record.dimension, record.sign));
        for (ShopRecord record : replacements) {
            validate(record);
            writes.put(key(record.dimension, record.sign), GSON.toJson(record));
        }
        ProtectionAndShops.DATABASE.change(MetadataDatabase.Table.SHOPS, deletes, writes);
        for (String key : deletes) records.remove(key);
        for (ShopRecord record : replacements) records.put(key(record.dimension, record.sign), record);
        rebuild();
    }
    public void save() {
        if (path == null) throw new IllegalStateException("Shop storage is not initialized");
        Map<String, String> rows = new LinkedHashMap<>();
        for (var row : records.entrySet()) { validate(row.getValue()); rows.put(row.getKey(), GSON.toJson(row.getValue())); }
        ProtectionAndShops.DATABASE.synchronize(Map.of(MetadataDatabase.Table.SHOPS, rows));
    }
    private void rebuild() {
        index.clear();
        for (ShopRecord record : records.values()) {
            add(record, record.sign);
            record.chests.forEach(pos -> add(record, pos));
            record.clusterChests.forEach(pos -> add(record, pos));
            record.supports.forEach(pos -> add(record, pos));
        }
    }
    private void add(ShopRecord record, long pos) { index.computeIfAbsent(key(record.dimension, pos), unused -> new LinkedHashSet<>()).add(record); }
    public void clear() { records.clear(); index.clear(); path = null; }
}
