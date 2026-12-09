package com.thenathe.vanillaplus.shop;

import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** Audits committed lock changes and reconciles world removals after their neighbor-update cascade. */
public final class ShopLifecycle {
    private static final ThreadLocal<Deque<Mutation>> MUTATIONS = ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<Deque<ServerPlayer>> ACTORS = ThreadLocal.withInitial(ArrayDeque::new);
    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Set<ServerLevel> REFRESH_FAILURES = new HashSet<>();
    private ShopLifecycle() { }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(ShopLifecycle::flush);
        ServerLifecycleEvents.SERVER_STOPPING.register(ShopLifecycle::flush);
    }
    public static void clear() { PENDING.clear(); REFRESH_FAILURES.clear(); MUTATIONS.remove(); ACTORS.remove(); }
    public static boolean changing() { return !MUTATIONS.get().isEmpty(); }
    public static boolean pendingDestruction() {
        return PENDING.stream().anyMatch(pending -> !pending.replacedSigns.isEmpty() || !pending.brokenChestPositions.isEmpty());
    }
    public static void beginPlayerBreak(ServerPlayer actor) { ACTORS.get().push(actor); }
    public static void endPlayerBreak() { if (!ACTORS.get().isEmpty()) ACTORS.get().pop(); }

    public static void changed(ServerPlayer actor, ShopRecord previous, ShopRecord current) {
        Set<ShopRecord> group = ShopService.linkedRecords(actor.level(), current);
        String names = String.join(", ", ShopService.accessNames(group));
        String message = (current.locked ? (previous == null ? "Chest locked" : "Lock edited") : (previous == null ? "Shop created" : "Shop edited")) + " at " + location(current)
            + ". Players: " + names + ".";
        if (previous != null) {
            Set<ShopRecord> before = new LinkedHashSet<>(group);
            before.remove(current);
            before.add(previous);
            String oldNames = String.join(", ", ShopService.accessNames(before));
            if (!oldNames.equals(names)) message += " Previous players: " + oldNames + ".";
        }
        if (current.locked) ShopService.success(actor, message);
        audit(current.dimension, actor.getGameProfile().name(), message);
    }

    /** Called at HEAD of the four-argument Level.setBlock, including nested neighbor changes. */
    public static void beforeBlockChange(ServerLevel level, BlockPos pos, BlockState replacement) {
        Pending pending = null;
        BlockState original = level.getBlockState(pos);
        boolean clusterRelevant = original.getBlock() instanceof ChestBlock || replacement.getBlock() instanceof ChestBlock
            || original.getBlock() instanceof SignBlock || replacement.getBlock() instanceof SignBlock;
        if (!original.equals(replacement)) {
            Set<ShopRecord> affected = new LinkedHashSet<>();
            for (ShopRecord record : ShopService.protecting(level, pos)) affected.addAll(ShopService.linkedRecords(level, record));
            if (original.getBlock() instanceof ChestBlock || replacement.getBlock() instanceof ChestBlock) {
                // A newly placed chest is not indexed yet, but may join a neighboring all-chests lock.
                for (Direction direction : Direction.values()) {
                    BlockPos neighbor = pos.relative(direction);
                    if (!level.hasChunkAt(neighbor)) continue;
                    for (ShopRecord record : ShopService.protecting(level, neighbor)) {
                        Set<ShopRecord> group = ShopService.linkedRecords(level, record);
                        if (group.stream().anyMatch(candidate -> candidate.allChests)) affected.addAll(group);
                    }
                }
            }
            if (!affected.isEmpty()) {
                ServerPlayer actor = ACTORS.get().peek();
                pending = new Pending(level, actor);
                for (ShopRecord record : affected) pending.capture(record);
                pending.positions.add(pos.asLong());
                // Cluster membership extends beyond each sign's physical attachment. Capture this
                // chest for its audit without treating it as another sign's attachment candidate.
                if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest)
                    pending.chestEntities.put(pos.asLong(), chest);
            }
        }
        MUTATIONS.get().push(new Mutation(level, pos.immutable(), clusterRelevant, pending));
    }

    public static void afterBlockChange(boolean successful) {
        Deque<Mutation> stack = MUTATIONS.get();
        if (stack.isEmpty()) return;
        Mutation mutation = stack.pop();
        Pending pending = mutation.pending;
        if (successful && mutation.clusterRelevant) ShopClusters.changed(mutation.level, mutation.pos);
        if (successful && pending != null) {
            for (long position : pending.positions) {
                SignBlockEntity original = pending.signEntities.get(position);
                if (original != null && pending.level.getBlockEntity(BlockPos.of(position)) != original)
                    pending.replacedSigns.add(pending.before.get(position));
                ChestBlockEntity originalChest = pending.chestEntities.get(position);
                if (originalChest != null && pending.level.getBlockEntity(BlockPos.of(position)) != originalChest) {
                    pending.brokenChestPositions.add(position);
                    for (ShopRecord record : pending.before.values()) {
                        if (pending.candidates.get(record.sign).contains(position))
                            pending.replacedChests.computeIfAbsent(record, unused -> new HashSet<>()).add(position);
                    }
                }
            }
            enqueue(pending);
        }
    }

    private static void enqueue(Pending pending) {
        // Collapse sign/support/chest cascades into one notification for the affected chest group.
        for (Iterator<Pending> iterator = PENDING.iterator(); iterator.hasNext();) {
            Pending existing = iterator.next();
            if (existing.level == pending.level && !Collections.disjoint(existing.before.keySet(), pending.before.keySet())) {
                existing.before.forEach(pending.before::putIfAbsent);
                existing.candidates.forEach((key, positions) -> pending.candidates.computeIfAbsent(key, unused -> new LinkedHashSet<>()).addAll(positions));
                pending.positions.addAll(existing.positions);
                existing.signEntities.forEach(pending.signEntities::putIfAbsent);
                existing.chestEntities.forEach(pending.chestEntities::putIfAbsent);
                pending.replacedSigns.addAll(existing.replacedSigns);
                existing.replacedChests.forEach((record, positions) -> pending.replacedChests.computeIfAbsent(record, unused -> new HashSet<>()).addAll(positions));
                pending.participants.addAll(existing.participants);
                pending.brokenChestPositions.addAll(existing.brokenChestPositions);
                pending.priorChestPositions.addAll(existing.priorChestPositions);
                if (pending.actor == null) pending.actor = existing.actor;
                iterator.remove();
            }
        }
        PENDING.add(pending);
    }

    /** Public so server integration tests can finish a block-change transaction deterministically. */
    public static void flush(MinecraftServer server) {
        List<Pending> work = new ArrayList<>(PENDING);
        PENDING.clear();
        List<Removal> committed = new ArrayList<>();
        for (Pending pending : work) {
            if (pending.level.getServer() != server) { enqueue(pending); continue; }
            try {
                Removal removal = reconcile(pending);
                if (removal != null) committed.add(removal);
            }
            catch (RuntimeException failure) {
                // Failed persistence leaves the original ownership index in place: never report an unlock.
                if (!pending.failureReported) {
                    ProtectionAndShops.LOGGER.error("[Shop] Could not save removed chest/sign ownership; protection remains active and will be retried.", failure);
                    pending.failureReported = true;
                }
                enqueue(pending);
            }
        }
        Set<ServerLevel> refreshed = new HashSet<>();
        for (ServerLevel level : server.getAllLevels()) {
            // Never replace marker identities while a removal transaction in that level is pending.
            if (PENDING.stream().anyMatch(pending -> pending.level == level)) continue;
            try {
                ShopClusters.refresh(level);
                REFRESH_FAILURES.remove(level);
                refreshed.add(level);
            } catch (RuntimeException failure) {
                if (REFRESH_FAILURES.add(level)) ProtectionAndShops.LOGGER.error(
                    "[Shop] Could not refresh connected chest protection; removal notifications will be retried.", failure);
            }
        }
        for (Removal removal : committed) {
            if (refreshed.contains(removal.pending.level)) notifyRemoval(removal);
            else enqueue(removal.pending);
        }
    }

    private static Removal reconcile(Pending pending) {
        ServerLevel level = pending.level;
        List<ShopRecord> removed = new ArrayList<>();
        List<ShopRecord> replacements = new ArrayList<>();
        boolean chestBroken = !pending.brokenChestPositions.isEmpty();
        boolean signBroken = !pending.replacedSigns.isEmpty();
        for (Map.Entry<Long, ShopRecord> entry : pending.before.entrySet()) {
            ShopRecord record = ShopService.at(level, BlockPos.of(entry.getKey()));
            if (record == null) continue;
            Set<Long> candidates = pending.candidates.get(entry.getKey());
            // Chunk unloads are never removals. Keep the queued observation until its data is available.
            if (!level.isLoaded(record.signPos()) || candidates.stream().anyMatch(pos -> !level.isLoaded(BlockPos.of(pos)))) {
                enqueue(pending);
                return null;
            }
            Set<Long> replaced = pending.replacedChests.getOrDefault(record, Set.of());
            // A new chest at the same coordinates is not the removed chest. A freshly saved
            // registration has a distinct record identity and may explicitly protect the replacement.
            List<Long> liveChests = candidates.stream().filter(pos -> !replaced.contains(pos)
                && level.getBlockState(BlockPos.of(pos)).getBlock() instanceof ChestBlock).sorted().toList();
            for (long pos : candidates) if (pending.positions.contains(pos) && !liveChests.contains(pos)) chestBroken = true;
            if (pending.replacedSigns.contains(record)
                || !(level.getBlockEntity(record.signPos()) instanceof SignBlockEntity)
                || (record.chest != null && liveChests.isEmpty())) {
                removed.add(record);
            } else if (record.chest != null && (!liveChests.contains(record.chest) || !new HashSet<>(record.chests).equals(new HashSet<>(liveChests)))) {
                ShopRecord updated = record.copy();
                updated.chest = liveChests.contains(record.chest) ? record.chest : liveChests.getFirst();
                updated.chests = new ArrayList<>(liveChests);
                replacements.add(updated);
            }
        }
        if (removed.isEmpty() && replacements.isEmpty() && !chestBroken && !signBroken) return null;
        ShopService.STORE.reconcile(removed, replacements);
        if (removed.isEmpty() && !chestBroken && !signBroken) return null;
        return new Removal(pending, removed, chestBroken);
    }

    /** All groups reconcile first, then clusters refresh once, then receipts describe final access. */
    private static void notifyRemoval(Removal removal) {
        Pending pending = removal.pending;
        ServerLevel level = pending.level;
        boolean chestBroken = removal.chestBroken;
        List<ShopRecord> removed = removal.removed;
        Set<ShopRecord> remaining = new LinkedHashSet<>();
        for (ShopRecord before : pending.before.values()) {
            ShopRecord current = ShopService.at(level, before.signPos());
            if (current != null) remaining.addAll(ShopService.linkedRecords(level, current));
        }
        // A new sign may have been attached during this tick; include every guard of the old chest positions.
        for (Set<Long> positions : pending.candidates.values()) for (long pos : positions)
            for (ShopRecord guard : ShopService.protecting(level, BlockPos.of(pos))) remaining.addAll(ShopService.linkedRecords(level, guard));
        ShopRecord reference = pending.before.values().iterator().next();
        String names = String.join(", ", ShopService.accessNames(pending.participants));
        String event = chestBroken ? "Chest broken" : (removed.stream().anyMatch(record -> record.locked) || pending.replacedSigns.stream().anyMatch(record -> record.locked)) ? "Lock sign broken" : "Shop sign broken";
        boolean unlocked = remaining.isEmpty();
        boolean partlyUnlocked = !unlocked && pending.priorChestPositions.stream().map(BlockPos::of)
            .anyMatch(pos -> level.hasChunkAt(pos) && level.getBlockState(pos).getBlock() instanceof ChestBlock
                && !ShopService.isProtected(level, pos));
        String eventLocation = chestBroken && !pending.brokenChestPositions.isEmpty()
            ? location(BlockPos.of(pending.brokenChestPositions.iterator().next())) : location(reference);
        String message = event + " at " + eventLocation + ". Players: " + names + ". "
            + (unlocked ? (chestBroken ? "Chest protection removed." : "Chest unlocked.")
                : (partlyUnlocked ? "Some connected chests unlocked. Remaining protected players: " : "Chest remains protected. Players: ")
                    + String.join(", ", ShopService.accessNames(remaining)) + ".");
        String actorName = pending.actor == null ? "environment/command" : pending.actor.name;
        audit(reference.dimension, actorName, message);
        Set<UUID> notified = new HashSet<>();
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            boolean actor = pending.actor != null && pending.actor.id.equals(player.getUUID());
            if (actor || attached(player, pending.participants)) {
                ShopService.message(player, message);
                notified.add(player.getUUID());
            }
        }
        // Player fixtures and disconnect timing need not make the acting player's own receipt disappear.
        if (pending.actor != null && !notified.contains(pending.actor.id) && !pending.actor.player.hasDisconnected())
            ShopService.message(pending.actor.player, message);
    }

    private static boolean attached(ServerPlayer player, Collection<ShopRecord> records) {
        return records.stream().anyMatch(record -> record.canAccess(player));
    }
    private static String location(ShopRecord record) {
        BlockPos pos = record.chest == null ? record.signPos() : BlockPos.of(record.chest);
        return location(pos);
    }
    private static String location(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
    private static void audit(String dimension, String actor, String message) {
        ProtectionAndShops.LOGGER.info("[Shop] {} {} ({})", actor, message, dimension);
    }
    private record Mutation(ServerLevel level, BlockPos pos, boolean clusterRelevant, Pending pending) { }
    private record Removal(Pending pending, List<ShopRecord> removed, boolean chestBroken) { }
    private record Actor(UUID id, String name, ServerPlayer player) { }
    private static final class Pending {
        final ServerLevel level;
        final Map<Long, ShopRecord> before = new LinkedHashMap<>();
        final Map<Long, Set<Long>> candidates = new LinkedHashMap<>();
        final Set<Long> positions = new LinkedHashSet<>();
        final Map<Long, SignBlockEntity> signEntities = new HashMap<>();
        final Map<Long, ChestBlockEntity> chestEntities = new HashMap<>();
        final Set<ShopRecord> replacedSigns = new HashSet<>();
        final Map<ShopRecord, Set<Long>> replacedChests = new HashMap<>();
        final Set<ShopRecord> participants = new LinkedHashSet<>();
        final Set<Long> brokenChestPositions = new LinkedHashSet<>();
        final Set<Long> priorChestPositions = new LinkedHashSet<>();
        Actor actor;
        boolean failureReported;
        Pending(ServerLevel level, ServerPlayer actor) {
            this.level = level;
            this.actor = actor == null ? null : new Actor(actor.getUUID(), actor.getGameProfile().name(), actor);
        }
        void capture(ShopRecord record) {
            before.put(record.sign, record);
            participants.add(record);
            if (level.hasChunkAt(record.signPos()) && level.getBlockEntity(record.signPos()) instanceof SignBlockEntity sign)
                signEntities.put(record.sign, sign);
            Set<Long> positions = candidates.computeIfAbsent(record.sign, unused -> new LinkedHashSet<>());
            positions.addAll(ShopService.chestPositions(level, record));
            priorChestPositions.addAll(positions);
            if (record.allChests) priorChestPositions.addAll(record.clusterChests);
            for (long position : positions) {
                BlockPos pos = BlockPos.of(position);
                if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof ChestBlockEntity chest)
                    chestEntities.put(position, chest);
            }
        }
    }
}
