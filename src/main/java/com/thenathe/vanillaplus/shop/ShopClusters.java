package com.thenathe.vanillaplus.shop;

import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import com.thenathe.vanillaplus.protection.claim.FieldService;
import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

/** Bounded, face-connected storage; physical inventories always remain in Minecraft's chunk data. */
public final class ShopClusters {
    public static final int MAX_CHESTS = 256;
    private static final Set<ServerLevel> DIRTY = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Map<String, String> ERRORS = new HashMap<>();
    private static boolean refreshing;
    private ShopClusters() { }
    public static void register() {
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> DIRTY.add(level));
        ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> DIRTY.add(level));
    }
    public static void clear() { DIRTY.clear(); ERRORS.clear(); refreshing = false; }
    public static void changed(ServerLevel level, BlockPos pos) { DIRTY.add(level); }
    private static String key(ShopRecord record) { return record.dimension + ":" + record.sign; }
    public static void ensure(ServerLevel level) {
        if (ProtectionAndShops.shopsEnabled() && !refreshing && !ShopLifecycle.changing() && !ShopLifecycle.pendingDestruction()) refresh(level);
    }
    private record Scan(Set<Long> positions, boolean complete, boolean oversized) { }
    private static Scan scan(ServerLevel level, BlockPos start, BlockPos proposed) {
        Set<Long> visited = new HashSet<>(), chests = new LinkedHashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>(); queue.add(start);
        boolean complete = true;
        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            if (!visited.add(pos.asLong()) || level.isOutsideBuildHeight(pos)) continue;
            if (!level.hasChunkAt(pos)) { complete = false; continue; }
            if (!pos.equals(proposed) && !(level.getBlockState(pos).getBlock() instanceof ChestBlock)) continue;
            chests.add(pos.asLong());
            if (chests.size() > MAX_CHESTS) return new Scan(chests, complete, true);
            for (Direction direction : Direction.values()) queue.add(pos.relative(direction));
        }
        return new Scan(chests, complete, false);
    }
    private static void requireComplete(Scan scan) {
        if (scan.oversized) throw new IllegalArgumentException("A chest cluster can contain at most 256 chest blocks (128 double chests).");
        if (!scan.complete) throw new IllegalArgumentException("The whole chest cluster and its edges must be loaded. Move closer to its other chests and try again.");
        if (scan.positions.isEmpty()) throw new IllegalArgumentException("This cluster needs an attached chest.");
    }
    public static List<Long> validateCreation(ServerPlayer player, ServerLevel level, BlockPos chest) {
        Scan scan = scan(level, chest, null); requireComplete(scan);
        validateJoin(player, level, scan.positions);
        return scan.positions.stream().sorted().toList();
    }
    private static void validateJoin(ServerPlayer player, ServerLevel level, Set<Long> positions) {
        Set<UUID> shopOwners = new HashSet<>();
        for (long packed : positions) {
            BlockPos pos = BlockPos.of(packed);
            if (!ProtectionHandler.canBreak(player, level, pos, false))
                throw new IllegalArgumentException("You must have permission to manage every chest before joining this cluster.");
            for (ShopRecord record : ShopService.STORE.protecting(FieldService.dimension(level), packed)) {
                if (!record.locked) shopOwners.add(record.owner);
            }
        }
        if (shopOwners.size() > 1) throw new IllegalArgumentException("Shops joined into one cluster must have the same shop owner.");
    }
    public static boolean canPlace(ServerPlayer player, ServerLevel level, BlockPos pos) {
        ensure(level);
        Scan combined = scan(level, pos, pos);
        boolean joins = combined.positions.stream().anyMatch(position -> ShopService.STORE.protecting(FieldService.dimension(level), position)
            .stream().anyMatch(guard -> guard.allChests));
        if (!joins) return true;
        try {
            Scan scan = combined; requireComplete(scan);
            Set<Long> existing = new LinkedHashSet<>(scan.positions); existing.remove(pos.asLong());
            validateJoin(player, level, existing);
            return true;
        } catch (IllegalArgumentException failure) { ShopService.error(player, failure.getMessage()); return false; }
    }
    /** Commands also cannot silently enlarge a registered cluster beyond its hard size limit. */
    public static boolean canSetChest(ServerLevel level, BlockPos pos, BlockState replacement) {
        if (!(replacement.getBlock() instanceof ChestBlock) || level.getBlockState(pos).getBlock() instanceof ChestBlock) return true;
        Scan proposed = scan(level, pos, pos);
        boolean joins = proposed.positions.stream().anyMatch(position -> ShopService.STORE.protecting(FieldService.dimension(level), position)
            .stream().anyMatch(guard -> guard.allChests));
        return !joins || (proposed.complete && !proposed.oversized);
    }
    public static void refresh(ServerLevel level) {
        if (refreshing || !DIRTY.remove(level)) return;
        refreshing = true;
        try {
            List<ShopRecord> updates = new ArrayList<>();
            Map<Long, Scan> components = new HashMap<>();
            for (ShopRecord record : ShopService.STORE.all()) {
                if (!record.allChests || !record.dimension.equals(FieldService.dimension(level))) continue;
                Scan scan = record.chest == null ? new Scan(Set.of(), true, false) : components.get(record.chest);
                if (scan == null) {
                    scan = scan(level, BlockPos.of(record.chest), null);
                    for (long position : scan.positions) components.put(position, scan);
                }
                if (!scan.complete || scan.oversized || scan.positions.isEmpty()) {
                    ERRORS.put(key(record), scan.oversized ? "The chest cluster exceeds its size limit." : "The whole chest cluster is not available. Load its chests before trading.");
                    continue; // Missing chunks never silently release saved ownership.
                }
                ERRORS.remove(key(record));
                List<Long> positions = scan.positions.stream().sorted().toList();
                if (!positions.equals(record.clusterChests)) {
                    ShopRecord updated = record.copy(); updated.clusterChests = new ArrayList<>(positions); updates.add(updated);
                }
            }
            if (!updates.isEmpty()) ShopService.STORE.reconcile(List.of(), updates);
        } catch (RuntimeException failure) { DIRTY.add(level); throw failure; }
        finally { refreshing = false; }
    }
    /** Cover newly attached blocks immediately, before deferred graph persistence at tick end. */
    public static Set<ShopRecord> pendingGuards(ServerLevel level, BlockPos pos) {
        if ((!DIRTY.contains(level) && !ShopLifecycle.pendingDestruction() && !ShopLifecycle.changing())
            || !(level.getBlockState(pos).getBlock() instanceof ChestBlock)) return Set.of();
        Set<ShopRecord> guards = new LinkedHashSet<>();
        for (long position : scan(level, pos, null).positions)
            for (ShopRecord record : ShopService.STORE.protecting(FieldService.dimension(level), position))
                if (record.allChests) guards.add(record);
        return guards;
    }
    public static Set<Long> positions(ServerLevel level, ShopRecord record) {
        ensure(level);
        Set<Long> positions = new TreeSet<>();
        for (ShopRecord guard : ShopService.linkedRecords(level, record)) if (guard.allChests) {
            String error = ERRORS.get(key(guard));
            if (error != null) throw new IllegalArgumentException(error);
            positions.addAll(guard.clusterChests);
        }
        if (positions.isEmpty()) positions.addAll(ShopService.chestPositions(level, record));
        return positions;
    }
    public static Container inventory(ServerLevel level, ShopRecord record) {
        if (record.chest == null) return null;
        List<Container> parts = new ArrayList<>();
        for (long position : positions(level, record)) {
            BlockPos pos = BlockPos.of(position);
            if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof ChestBlockEntity chest))
                throw new IllegalArgumentException("The whole shop inventory must be loaded and available before trading.");
            parts.add(chest); // Each physical half once; never wrap an already-combined double chest.
        }
        return new ClusterContainer(parts);
    }
    public static final class ClusterContainer implements Container {
        private final List<Container> parts;
        private final int[] offsets;
        private final int size;
        public ClusterContainer(List<Container> parts) {
            this.parts = List.copyOf(parts); offsets = new int[parts.size()];
            int total = 0; for (int i=0;i<parts.size();i++) { offsets[i]=total; total+=parts.get(i).getContainerSize(); } size=total;
        }
        private int part(int slot) {
            if (slot<0 || slot>=size) throw new IndexOutOfBoundsException(slot);
            int index=Arrays.binarySearch(offsets,slot); return index>=0?index:-index-2;
        }
        public int getContainerSize() { return size; }
        public boolean isEmpty() { return parts.stream().allMatch(Container::isEmpty); }
        public ItemStack getItem(int slot) { int i=part(slot); return parts.get(i).getItem(slot-offsets[i]); }
        public ItemStack removeItem(int slot,int count) { int i=part(slot); return parts.get(i).removeItem(slot-offsets[i],count); }
        public ItemStack removeItemNoUpdate(int slot) { int i=part(slot); return parts.get(i).removeItemNoUpdate(slot-offsets[i]); }
        public void setItem(int slot,ItemStack item) { int i=part(slot); parts.get(i).setItem(slot-offsets[i],item); }
        public boolean canPlaceItem(int slot,ItemStack item) { int i=part(slot); return parts.get(i).canPlaceItem(slot-offsets[i],item); }
        public void setChanged() { parts.forEach(Container::setChanged); }
        public boolean stillValid(Player player) { return parts.stream().allMatch(part -> part.stillValid(player)); }
        public void clearContent() { parts.forEach(Container::clearContent); }
    }
}
