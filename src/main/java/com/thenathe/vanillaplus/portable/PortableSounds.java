package com.thenathe.vanillaplus.portable;

import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * The open and close sounds of a box or ender chest opened from an item, played where the player stands so everyone
 * nearby hears them, at the volume and pitch the placed blocks use.
 *
 * <p>Moving between an opened item and a box opened from inside it closes one screen and opens the other in the same
 * tick. A close waits until the end of the tick; if another opened item takes its place first, neither sound plays.
 */
public final class PortableSounds {
    private static final float VOLUME = 0.5F;
    private static final float BASE_PITCH = 0.9F;
    private static final float PITCH_SPREAD = 0.1F;

    private static final Map<UUID, PendingClose> PENDING_CLOSE = new HashMap<>();

    private record PendingClose(ServerLevel level, Vec3 position, SoundEvent sound) {
    }

    private PortableSounds() {
    }

    static void opened(PortableSession session) {
        ServerPlayer player = session.player();
        if (PENDING_CLOSE.remove(player.getUUID()) != null || !ServerConfig.get().openingSounds) {
            return;
        }
        play(player.level(), player.position(), openSound(session.kind()));
    }

    static void closed(PortableSession session) {
        if (!ServerConfig.get().openingSounds) {
            return;
        }
        ServerPlayer player = session.player();
        PENDING_CLOSE.put(player.getUUID(), new PendingClose(player.level(), player.position(), closeSound(session.kind())));
    }

    /** Plays the closes that nothing replaced. Run at the end of each server tick. */
    static void flush() {
        if (PENDING_CLOSE.isEmpty()) {
            return;
        }
        for (PendingClose close : PENDING_CLOSE.values()) {
            play(close.level(), close.position(), close.sound());
        }
        PENDING_CLOSE.clear();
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
