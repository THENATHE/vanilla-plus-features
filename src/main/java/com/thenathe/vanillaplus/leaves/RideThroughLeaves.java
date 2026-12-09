package com.thenathe.vanillaplus.leaves;

import com.thenathe.vanillaplus.config.FeatureSwitches;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.network.WheelPayloads;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;

/**
 * Riding through leaves. A mount steered by a player passes through leaves, but only when that player's client has
 * this part of the mod: a ridden mount's movement is worked out on the rider's client, and the server re-checks it
 * against its own collision, so both sides must agree. Players without it (unmodded clients, or older copies of the
 * mod that never send the hello) keep vanilla's collision on both sides and are never corrected.
 */
public final class RideThroughLeaves {
    /** Raised when the rules change in a way an older client of the mod would get wrong. */
    public static final int PROTOCOL_VERSION = 1;
    public static final TagKey<EntityType<?>> MOUNTS =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(WheelPayloads.NAMESPACE, "rides_through_leaves"));
    /** After the rider gets off, the mount keeps passing through for this long so it can walk out of a canopy. */
    public static final int GRACE_TICKS = 40;
    private static final int NEVER_STEERED = Integer.MIN_VALUE;

    // The integrated server and the client share this class in singleplayer, so each side keeps its own state.
    private static final Set<UUID> CAPABLE_PLAYERS = ConcurrentHashMap.newKeySet();
    private static volatile boolean clientEnabled;

    private RideThroughLeaves() {
    }

    public static void initialize() {
        PayloadTypeRegistry.serverboundPlay().register(LeavesPayloads.Hello.TYPE, LeavesPayloads.Hello.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(LeavesPayloads.State.TYPE, LeavesPayloads.State.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(LeavesPayloads.Hello.TYPE, (payload, context) -> {
            if (acceptsProtocol(payload.protocolVersion())) {
                CAPABLE_PLAYERS.add(context.player().getUUID());
                sendState(context.player());
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> CAPABLE_PLAYERS.remove(handler.player.getUUID()));
        FeatureSwitches.register("ride_through_leaves", config -> config.rideThroughLeaves, (server, on) -> settingsChanged(server));
    }

    /** A client of this protocol version or newer follows the same collision rules as this server. */
    public static boolean acceptsProtocol(int clientVersion) {
        return clientVersion >= PROTOCOL_VERSION;
    }

    public static boolean withinGrace(int now, int lastSteeredTick) {
        return lastSteeredTick != NEVER_STEERED && now - lastSteeredTick >= 0 && now - lastSteeredTick <= GRACE_TICKS;
    }

    public static int neverSteered() {
        return NEVER_STEERED;
    }

    /** Tells every capable player whether the server switch is on, after it changes. */
    private static void settingsChanged(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (CAPABLE_PLAYERS.contains(player.getUUID())) {
                sendState(player);
            }
        }
    }

    private static void sendState(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, LeavesPayloads.State.TYPE)) {
            ServerPlayNetworking.send(player, new LeavesPayloads.State(ServerConfig.get().rideThroughLeaves));
        }
    }

    /** Client side: the server said whether this player's mounts may pass. Cleared on disconnect. */
    public static void setClientEnabled(boolean enabled) {
        clientEnabled = enabled;
    }

    /**
     * Whether leaves are no obstacle for {@code entity}: a tagged mount steered by a player who may, the steering
     * player themselves (so the camera doesn't snag on leaves), or a mount that was steered a moment ago.
     */
    public static boolean passesThrough(Entity entity) {
        boolean clientSide = entity.level().isClientSide();
        boolean anyoneMayPass = clientSide ? clientEnabled : !CAPABLE_PLAYERS.isEmpty() && ServerConfig.get().rideThroughLeaves;
        if (!anyoneMayPass) {
            return false;
        }
        if (entity instanceof Player player) {
            Entity mount = player.getVehicle();
            return mount != null && mount.getControllingPassenger() == player && mount.is(MOUNTS)
                    && mayPass(player, clientSide);
        }
        if (!entity.is(MOUNTS)) {
            return false;
        }
        LeafGrace grace = (LeafGrace) entity;
        if (entity.getControllingPassenger() instanceof Player rider && mayPass(rider, clientSide)) {
            grace.vanillaPlus$setLastSteeredTick(entity.tickCount);
            return true;
        }
        return withinGrace(entity.tickCount, grace.vanillaPlus$lastSteeredTick());
    }

    private static boolean mayPass(Player rider, boolean clientSide) {
        // On a client only the local player's own mount is worked out there; other riders' mounts follow the server.
        return clientSide ? rider.isLocalPlayer() : CAPABLE_PLAYERS.contains(rider.getUUID());
    }
}
