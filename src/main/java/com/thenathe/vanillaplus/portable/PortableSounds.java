package com.thenathe.vanillaplus.portable;

import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/**
 * What others notice of a box or ender chest opened from an item, where the player stands: the placed block's open and
 * close sounds, at its volume and pitch, and the vibrations sculk sensors and wardens feel. Crafting stations have
 * neither, as when placed.
 *
 * <p>Moving between an opened item and a box opened from inside it closes one screen and opens the other in the same
 * tick. A close waits until the end of the tick; if another opened item takes its place first, neither is noticed.
 */
public final class PortableSounds {
    private static final float VOLUME = 0.5F;
    private static final float BASE_PITCH = 0.9F;
    private static final float PITCH_SPREAD = 0.1F;

    private static final Map<UUID, PendingClose> PENDING_CLOSE = new HashMap<>();

    private record PendingClose(ServerPlayer player, ServerLevel level, Vec3 position, PortableKind kind) {
    }

    private PortableSounds() {
    }

    static void opened(PortableSession session) {
        ServerPlayer player = session.player();
        if (PENDING_CLOSE.remove(player.getUUID()) != null || session.kind() == PortableKind.CRAFTING_STATION) {
            return;
        }
        notice(player, player.level(), player.position(), openSound(session.kind()), GameEvent.CONTAINER_OPEN);
    }

    static void closed(PortableSession session) {
        PortableSession box = openBox(session);
        if (box != null) {
            ServerPlayer player = session.player();
            PENDING_CLOSE.put(player.getUUID(), new PendingClose(player, player.level(), player.position(), box.kind()));
        }
    }

    /** The box or ender chest that counts as open: the session's own, or the one a station was opened from. */
    private static PortableSession openBox(PortableSession session) {
        PortableSession current = session;
        while (current.kind() == PortableKind.CRAFTING_STATION) {
            if (!(current.parent() instanceof ParentScreen.Portable parent)) {
                return null;
            }
            current = parent.session();
        }
        return current;
    }

    /** Carries out the closes that nothing replaced. Run at the end of each server tick. */
    static void flush() {
        if (PENDING_CLOSE.isEmpty()) {
            return;
        }
        for (PendingClose close : PENDING_CLOSE.values()) {
            notice(close.player(), close.level(), close.position(), closeSound(close.kind()), GameEvent.CONTAINER_CLOSE);
        }
        PENDING_CLOSE.clear();
    }

    private static void notice(ServerPlayer player, ServerLevel level, Vec3 position, SoundEvent sound, Holder<GameEvent> vibration) {
        if (ServerConfig.get().openingSounds) {
            play(level, position, sound);
        }
        if (ServerConfig.get().openingCounts) {
            level.gameEvent(player, vibration, position);
        }
    }

    private static void play(ServerLevel level, Vec3 position, SoundEvent sound) {
        float pitch = level.getRandom().nextFloat() * PITCH_SPREAD + BASE_PITCH;
        level.playSound(null, position.x, position.y, position.z, sound, SoundSource.BLOCKS, VOLUME, pitch);
    }

    private static SoundEvent openSound(PortableKind kind) {
        return kind == PortableKind.SHULKER_BOX ? SoundEvents.SHULKER_BOX_OPEN : SoundEvents.ENDER_CHEST_OPEN;
    }

    private static SoundEvent closeSound(PortableKind kind) {
        return kind == PortableKind.SHULKER_BOX ? SoundEvents.SHULKER_BOX_CLOSE : SoundEvents.ENDER_CHEST_CLOSE;
    }
}
