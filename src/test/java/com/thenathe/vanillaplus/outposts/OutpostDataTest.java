package com.thenathe.vanillaplus.outposts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import com.google.gson.JsonElement;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.Test;

class OutpostDataTest {
    static final Identifier OUTPOST = Identifier.withDefaultNamespace("pillager_outpost");
    static final BoundingBox BOX = new BoundingBox(100, 60, 200, 130, 90, 230);
    static final ChunkPos START = new ChunkPos(6, 12);

    @Test
    void clearsOnTheLastKillNeeded() {
        OutpostData data = new OutpostData();
        OutpostData.Outpost outpost = data.get(OUTPOST, START, BOX);
        assertFalse(data.addKill(outpost, 3));
        assertFalse(data.addKill(outpost, 3));
        assertTrue(data.addKill(outpost, 3), "the third kill clears it");
        assertFalse(data.addKill(outpost, 3), "kills after clearing change nothing");
        assertEquals(3, outpost.kills());
        assertTrue(data.inClearedOutpost(new BlockPos(115, 70, 215)));
        assertFalse(data.inClearedOutpost(new BlockPos(131, 70, 215)), "just outside the box");
    }

    @Test
    void aResetStartsTheCountOver() {
        OutpostData data = new OutpostData();
        OutpostData.Outpost outpost = data.get(OUTPOST, START, BOX);
        data.addKill(outpost, 1);
        data.setCleared(outpost, false);
        assertFalse(outpost.cleared());
        assertEquals(0, outpost.kills());
        assertFalse(data.inClearedOutpost(new BlockPos(115, 70, 215)));
    }

    @Test
    void oneRecordPerOutpost() {
        OutpostData data = new OutpostData();
        assertSame(data.get(OUTPOST, START, BOX), data.get(OUTPOST, START, BOX));
        assertEquals(1, data.all().size());
    }

    @Test
    void savedProgressLoadsBack() {
        OutpostData data = new OutpostData();
        OutpostData.Outpost cleared = data.get(OUTPOST, START, BOX);
        data.addKill(cleared, 1);
        OutpostData.Outpost started = data.get(OUTPOST, new ChunkPos(-40, 3), new BoundingBox(-640, 60, 48, -610, 90, 78));
        data.addKill(started, 10);

        JsonElement saved = OutpostData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        OutpostData loaded = OutpostData.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();

        assertEquals(2, loaded.all().size());
        assertTrue(loaded.get(OUTPOST, START, BOX).cleared());
        assertEquals(1, loaded.get(OUTPOST, new ChunkPos(-40, 3), BOX).kills());
        assertTrue(loaded.inClearedOutpost(new BlockPos(115, 70, 215)));
    }

    @Test
    void distanceIsMeasuredToTheBoxEdge() {
        assertEquals(0.0, ClearableOutposts.horizontalDistance(BOX, new BlockPos(110, 0, 210)), "inside, at any height");
        assertEquals(10.0, ClearableOutposts.horizontalDistance(BOX, new BlockPos(140, 70, 215)));
        assertEquals(5.0, ClearableOutposts.horizontalDistance(BOX, new BlockPos(97, 70, 196)));
    }
}
