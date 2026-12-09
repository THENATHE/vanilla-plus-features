package com.thenathe.vanillaplus.catchup;

import com.mojang.serialization.Codec;
import com.thenathe.vanillaplus.VanillaPlusFeatures;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;

/**
 * When a chunk last had random ticks, on the {@link CatchUpClock catch-up clock}, saved with the chunk.
 *
 * <p>Only chunks players have spent enough time in get one. The value changes every tick the chunk ticks, so it is
 * kept in this mutable holder and changed in place: replacing the attachment each tick would mark the chunk as
 * changed and have every lived-in chunk written to disk at every autosave. Instead {@link CatchUp} marks the chunk
 * changed when it stops ticking, unloads or the server stops, so the saved value is never behind.
 *
 * <p>Time found missing but not yet caught up is owed. It is saved as if the chunk had last ticked that much
 * earlier, so a chunk that unloads again before its turn comes asks for the same time next load, never twice.
 */
public final class ChunkStamp {
    private static final Codec<ChunkStamp> CODEC = Codec.LONG.xmap(ChunkStamp::new, ChunkStamp::savedValue);
    public static final AttachmentType<ChunkStamp> TYPE = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(VanillaPlusFeatures.MOD_ID, "catch_up_clock"), builder -> builder.persistent(CODEC));

    private long lastTicked;
    private long owed;
    private boolean queued;

    public ChunkStamp(long lastTicked) {
        this.lastTicked = lastTicked;
    }

    public long lastTicked() {
        return lastTicked;
    }

    void setLastTicked(long clock) {
        lastTicked = clock;
    }

    long owed() {
        return owed;
    }

    void addOwed(long ticks, long most) {
        owed = Math.min(most, owed + ticks);
    }

    /** Hands the owed time to a catch-up that is about to apply it. */
    long takeOwed() {
        long taken = owed;
        owed = 0;
        return taken;
    }

    boolean isQueued() {
        return queued;
    }

    void setQueued(boolean queued) {
        this.queued = queued;
    }

    private long savedValue() {
        return lastTicked - owed;
    }
}
