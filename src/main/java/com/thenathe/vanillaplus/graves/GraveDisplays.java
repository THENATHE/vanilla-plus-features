package com.thenathe.vanillaplus.graves;

import com.mojang.math.Transformation;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The owner's name above a grave and its optional glowing outline. Both are display entities that exist only in
 * packets: the server never adds them to the world, so they are never saved, never show up in entity selectors and
 * can't be left behind when a grave goes. Every second each player is sent the ones near them and told to forget
 * the ones that went away.
 */
final class GraveDisplays {
    private static final double RANGE = 64;
    /** The datapack's view ranges: from the usual distance, or only from right next to the grave. */
    private static final float FAR_VIEW_RANGE = 1.0F;
    private static final float NEAR_VIEW_RANGE = 0.025F;

    /** The display entities made for each grave, reused for every player who sees it. */
    private static final Map<Integer, Shown> MADE = new HashMap<>();
    /** The graves each player has been sent. */
    private static final Map<UUID, Set<Integer>> SENT = new HashMap<>();
    private static String madeWithSettings = "";

    private record Shown(List<Entity> entities) {
        int[] ids() {
            return entities.stream().mapToInt(Entity::getId).toArray();
        }
    }

    private GraveDisplays() {
    }

    static void refresh(MinecraftServer server, GraveData data) {
        ServerConfig config = ServerConfig.get();
        String settings = config.graveShowName + "/" + config.graveNameFromAfar + "/" + config.graveGlowing;
        if (!settings.equals(madeWithSettings)) {
            // The look changed: take every display down and send them again as they are now.
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                hideAll(player);
            }
            MADE.clear();
            madeWithSettings = settings;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Set<Integer> sent = SENT.computeIfAbsent(player.getUUID(), id -> new HashSet<>());
            Set<Integer> wanted = new HashSet<>();
            for (Grave grave : data.all()) {
                if (grave.dimension().equals(player.level().dimension().identifier())
                        && Vec3.atCenterOf(grave.pos()).closerThan(player.position(), RANGE)) {
                    wanted.add(grave.id());
                }
            }
            List<Integer> gone = new ArrayList<>();
            for (int id : sent) {
                if (!wanted.contains(id)) {
                    gone.add(id);
                }
            }
            for (int id : gone) {
                Shown shown = MADE.get(id);
                if (shown != null) {
                    player.connection.send(new ClientboundRemoveEntitiesPacket(shown.ids()));
                }
                sent.remove(id);
            }
            for (int id : wanted) {
                if (sent.add(id)) {
                    Grave grave = data.byId(id);
                    send(player, MADE.computeIfAbsent(id, key -> make(player.level(), grave, config)));
                }
            }
        }
    }

    private static Shown make(ServerLevel level, Grave grave, ServerConfig config) {
        List<Entity> entities = new ArrayList<>();
        if (config.graveShowName) {
            Display.TextDisplay name = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level);
            name.setPos(grave.pos().getX() + 0.5, grave.pos().getY() + 1.05, grave.pos().getZ() + 0.5);
            name.setText(Component.translatableWithFallback("vanilla_plus_features.grave.label", "Here lies %s",
                    Component.literal(grave.ownerName())));
            name.setBillboardConstraints(Display.BillboardConstraints.VERTICAL);
            name.setTransformation(new Transformation(null, null, new Vector3f(0.7F), null));
            name.setViewRange(config.graveNameFromAfar ? FAR_VIEW_RANGE : NEAR_VIEW_RANGE);
            entities.add(name);
        }
        if (config.graveGlowing) {
            // A copy of the grave block a hair larger than it, so its outline glows around the real one.
            Display.BlockDisplay outline = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
            outline.setPos(grave.pos().getX(), grave.pos().getY(), grave.pos().getZ());
            outline.setBlockState(GraveBlocks.state(grave.facing(), false));
            outline.setTransformation(new Transformation(new Vector3f(-0.005F), null, new Vector3f(1.01F), null));
            outline.setGlowingTag(true);
            entities.add(outline);
        }
        return new Shown(entities);
    }

    private static void send(ServerPlayer player, Shown shown) {
        for (Entity entity : shown.entities()) {
            player.connection.send(new ClientboundAddEntityPacket(entity.getId(), entity.getUUID(), entity.getX(),
                    entity.getY(), entity.getZ(), 0, 0, entity.getType(), 0, Vec3.ZERO, 0));
            var values = entity.getEntityData().getNonDefaultValues();
            if (values != null) {
                player.connection.send(new ClientboundSetEntityDataPacket(entity.getId(), values));
            }
        }
    }

    /** A grave went: everyone who was shown its displays is told to remove them. */
    static void forget(MinecraftServer server, Grave grave) {
        Shown shown = MADE.remove(grave.id());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Set<Integer> sent = SENT.get(player.getUUID());
            if (sent != null && sent.remove(grave.id()) && shown != null) {
                player.connection.send(new ClientboundRemoveEntitiesPacket(shown.ids()));
            }
        }
    }

    private static void hideAll(ServerPlayer player) {
        Set<Integer> sent = SENT.remove(player.getUUID());
        if (sent == null) {
            return;
        }
        for (int id : sent) {
            Shown shown = MADE.get(id);
            if (shown != null) {
                player.connection.send(new ClientboundRemoveEntitiesPacket(shown.ids()));
            }
        }
    }

    /**
     * A player who respawned, changed dimension or left starts from nothing: a new client level has none of the
     * displays, and the next refresh sends the ones near them again.
     */
    static void forgetPlayer(ServerPlayer player) {
        SENT.remove(player.getUUID());
    }

    static void clear() {
        MADE.clear();
        SENT.clear();
        madeWithSettings = "";
    }
}
