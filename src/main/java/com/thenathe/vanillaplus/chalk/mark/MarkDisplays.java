package com.thenathe.vanillaplus.chalk.mark;

import com.thenathe.vanillaplus.chalk.Chalk;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.mixin.chalk.DisplayAccessor;
import com.thenathe.vanillaplus.mixin.chalk.ItemDisplayAccessor;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Shows marks to players as item display entities that exist only in packets. The server never
 * creates or saves an entity: a player is sent the displays for a chunk right after the chunk itself,
 * and told to remove them when the chunk is dropped. Changes go to everyone who has the chunk.
 */
public final class MarkDisplays {
    /** Display IDs per level, then per chunk, then per mark (space and face). */
    private static final Map<ResourceKey<Level>, Long2ObjectMap<Map<MarkKey, Handle>>> HANDLES = new HashMap<>();
    /** Bundles hold at most 4096 packets; two per mark leaves room to spare. */
    private static final int MARKS_PER_BUNDLE = 1000;
    /** ItemDisplayRenderer turns every item half a turn about Y; this undoes it. */
    private static final Quaternionf UNDO_RENDERER_TURN = new Quaternionf().rotationY((float) Math.PI);
    /** Lifts the model from the block's floor, where the entity stands, to its center. */
    private static final Vector3f TO_BLOCK_CENTER = new Vector3f(0, 0.5f, 0);

    private record MarkKey(long space, Direction face) {
        static MarkKey of(Mark mark) {
            return new MarkKey(mark.space().asLong(), mark.face());
        }
    }

    private record Handle(int entityId, UUID uuid) {
    }

    private MarkDisplays() {
    }

    public static void show(ServerLevel level, Mark mark) {
        List<ServerPlayer> watching = watching(level, mark.space());
        if (watching.isEmpty()) {
            return;
        }
        Packet<ClientGamePacketListener> packet = new ClientboundBundlePacket(spawnPackets(level, mark));
        for (ServerPlayer player : watching) {
            player.connection.send(packet);
        }
    }

    public static void hide(ServerLevel level, Mark mark) {
        Handle handle = release(level, mark);
        if (handle == null) {
            return;
        }
        ClientboundRemoveEntitiesPacket packet = new ClientboundRemoveEntitiesPacket(handle.entityId());
        for (ServerPlayer player : watching(level, mark.space())) {
            player.connection.send(packet);
        }
    }

    /** Sends a chunk's marks to a player who has just been sent the chunk. */
    public static void sendChunk(ServerPlayer player, ServerLevel level, LevelChunk chunk) {
        ChunkMarks marks = chunk.getAttached(Marks.ATTACHMENT);
        if (marks == null) {
            return;
        }
        List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>();
        for (Mark mark : marks.all()) {
            packets.addAll(spawnPackets(level, mark));
            if (packets.size() >= MARKS_PER_BUNDLE * 2) {
                player.connection.send(new ClientboundBundlePacket(packets));
                packets = new ArrayList<>();
            }
        }
        if (!packets.isEmpty()) {
            player.connection.send(new ClientboundBundlePacket(packets));
        }
    }

    /** Removes a chunk's marks from a player whose client is about to forget the chunk. */
    public static void forgetChunk(ServerPlayer player, ServerLevel level, ChunkPos pos) {
        Long2ObjectMap<Map<MarkKey, Handle>> chunks = HANDLES.get(level.dimension());
        Map<MarkKey, Handle> handles = chunks == null ? null : chunks.get(pos.pack());
        if (handles == null || handles.isEmpty()) {
            return;
        }
        int[] ids = handles.values().stream().mapToInt(Handle::entityId).toArray();
        player.connection.send(new ClientboundRemoveEntitiesPacket(ids));
    }

    /** Called when the server unloads a chunk. Its players have already been told to forget it. */
    public static void chunkUnloaded(ServerLevel level, ChunkPos pos) {
        Long2ObjectMap<Map<MarkKey, Handle>> chunks = HANDLES.get(level.dimension());
        if (chunks != null) {
            chunks.remove(pos.pack());
        }
    }

    public static void clear() {
        HANDLES.clear();
    }

    /** Sends every player the marks in the chunks they have, after chalk was switched on. */
    public static void showAll(MinecraftServer server) {
        Set<LevelChunk> rechecked = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerLevel level = player.level();
            player.getChunkTrackingView().forEach(pos -> {
                LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x(), pos.z());
                if (chunk == null) {
                    return;
                }
                sendChunk(player, level, chunk);
                if (rechecked.add(chunk)) {
                    MarkCleanup.recheckChunk(level, chunk);
                }
            });
        }
    }

    /** Takes every mark off every player's screen and forgets the display IDs, after chalk was switched off. */
    public static void hideAll(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Long2ObjectMap<Map<MarkKey, Handle>> chunks = HANDLES.get(player.level().dimension());
            if (chunks == null) {
                continue;
            }
            int[] ids = chunks.values().stream().flatMap(handles -> handles.values().stream())
                    .mapToInt(Handle::entityId).toArray();
            if (ids.length > 0) {
                player.connection.send(new ClientboundRemoveEntitiesPacket(ids));
            }
        }
        HANDLES.clear();
    }

    private static List<ServerPlayer> watching(ServerLevel level, BlockPos space) {
        ChunkPos chunk = ChunkPos.containing(space);
        return level.getChunkSource().chunkMap.getPlayers(chunk, false);
    }

    private static Handle handle(ServerLevel level, Mark mark) {
        long chunk = ChunkPos.pack(SectionPos.blockToSectionCoord(mark.space().getX()), SectionPos.blockToSectionCoord(mark.space().getZ()));
        return HANDLES.computeIfAbsent(level.dimension(), key -> new Long2ObjectOpenHashMap<>())
                .computeIfAbsent(chunk, key -> new HashMap<>())
                .computeIfAbsent(MarkKey.of(mark), key -> new Handle(level.getNextEntityId(), UUID.randomUUID()));
    }

    private static Handle release(ServerLevel level, Mark mark) {
        Long2ObjectMap<Map<MarkKey, Handle>> chunks = HANDLES.get(level.dimension());
        if (chunks == null) {
            return null;
        }
        long chunk = ChunkPos.pack(SectionPos.blockToSectionCoord(mark.space().getX()), SectionPos.blockToSectionCoord(mark.space().getZ()));
        Map<MarkKey, Handle> handles = chunks.get(chunk);
        return handles == null ? null : handles.remove(MarkKey.of(mark));
    }

    private static List<Packet<? super ClientGamePacketListener>> spawnPackets(ServerLevel level, Mark mark) {
        Handle handle = handle(level, mark);
        BlockPos space = mark.space();
        ClientboundAddEntityPacket add = new ClientboundAddEntityPacket(handle.entityId(), handle.uuid(),
                space.getX() + 0.5, space.getY(), space.getZ() + 0.5, 0.0f, 0.0f,
                EntityTypes.ITEM_DISPLAY, 0, Vec3.ZERO, 0.0);
        ClientboundSetEntityDataPacket data = new ClientboundSetEntityDataPacket(handle.entityId(), displayData(mark));
        return List.of(add, data);
    }

    private static List<SynchedEntityData.DataValue<?>> displayData(Mark mark) {
        ItemStack model = new ItemStack(Items.PAPER);
        model.set(DataComponents.ITEM_MODEL, Chalk.id("mark/" + mark.variant().color().getSerializedName()
                + "_" + mark.shape().modelName()));
        float viewRange = ServerConfig.get().chalkViewDistance / 64.0f;

        List<SynchedEntityData.DataValue<?>> values = new ArrayList<>();
        values.add(SynchedEntityData.DataValue.create(DisplayAccessor.vanillaChalk$translation(), TO_BLOCK_CENTER));
        values.add(SynchedEntityData.DataValue.create(DisplayAccessor.vanillaChalk$leftRotation(),
                MarkGeometry.rotation(mark.face(), mark.region())));
        values.add(SynchedEntityData.DataValue.create(DisplayAccessor.vanillaChalk$rightRotation(), UNDO_RENDERER_TURN));
        values.add(SynchedEntityData.DataValue.create(DisplayAccessor.vanillaChalk$viewRange(), viewRange));
        // The culling box: one block wide and tall, standing on the entity's position.
        values.add(SynchedEntityData.DataValue.create(DisplayAccessor.vanillaChalk$width(), 1.0f));
        values.add(SynchedEntityData.DataValue.create(DisplayAccessor.vanillaChalk$height(), 1.0f));
        if (mark.variant().glow()) {
            values.add(SynchedEntityData.DataValue.create(DisplayAccessor.vanillaChalk$brightnessOverride(),
                    Brightness.FULL_BRIGHT.pack()));
        }
        values.add(SynchedEntityData.DataValue.create(ItemDisplayAccessor.vanillaChalk$itemStack(), model));
        values.add(SynchedEntityData.DataValue.create(ItemDisplayAccessor.vanillaChalk$itemDisplay(),
                ItemDisplayContext.NONE.getId()));
        return values;
    }
}
