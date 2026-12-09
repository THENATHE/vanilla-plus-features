package com.thenathe.vanillaplus.chalk;

import com.thenathe.vanillaplus.chalk.legacy.LegacyChunkUpgrade;
import com.thenathe.vanillaplus.chalk.mark.ChunkMarks;
import com.thenathe.vanillaplus.chalk.mark.Mark;
import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegacyChunkUpgradeTest {
    @BeforeAll
    static void defaultSettings() {
        ServerConfig.useWithoutFile(new ServerConfig());
    }

    @Test
    void convertsBothPaletteFormsAndKeepsOtherBlocks() {
        ListTag palette = new ListTag();
        palette.add(StringTag.valueOf("minecraft:stone"));
        CompoundTag red = new CompoundTag();
        red.putString("id", "chalk:red_chalk_mark");
        CompoundTag properties = new CompoundTag();
        properties.putString("facing", "up");
        properties.putString("orientation", "3");
        red.put("properties", properties);
        palette.add(red);
        // All-default properties are saved as a bare string: facing north, orientation 0.
        palette.add(StringTag.valueOf("chalk:blue_glow_chalk_mark"));

        SimpleBitStorage storage = new SimpleBitStorage(4, 4096);
        storage.set(index(1, 0, 2), 1);
        storage.set(index(5, 3, 7), 2);
        CompoundTag states = new CompoundTag();
        states.put("palette", palette);
        states.putLongArray("data", storage.getRaw());
        CompoundTag section = new CompoundTag();
        section.putByte("Y", (byte) -1);
        section.put("block_states", states);
        ListTag sections = new ListTag();
        sections.add(section);
        CompoundTag chunk = new CompoundTag();
        chunk.putInt("xPos", 2);
        chunk.putInt("zPos", -3);
        chunk.put("sections", sections);
        chunk.putBoolean("isLightOn", true);

        LegacyChunkUpgrade.upgrade(chunk);

        assertEquals(StringTag.valueOf("minecraft:stone"), palette.get(0));
        assertEquals(StringTag.valueOf("minecraft:air"), palette.get(1));
        CompoundTag light = (CompoundTag) palette.get(2);
        assertEquals("minecraft:light", light.getStringOr("id", ""));
        assertEquals("7", light.getCompoundOrEmpty("properties").getStringOr("level", ""));
        assertFalse(chunk.getBooleanOr("isLightOn", true), "relight requested for the new light block");

        CompoundTag attached = chunk.getCompoundOrEmpty("fabric:attachments");
        List<Mark> marks = ChunkMarks.CODEC.parse(NbtOps.INSTANCE, attached.get("vanilla_chalk:marks")).getOrThrow().all();
        assertEquals(2, marks.size());
        Mark redMark = marks.stream().filter(mark -> mark.variant().color() == DyeColor.RED).findFirst().orElseThrow();
        assertEquals(new BlockPos(33, -16, -46), redMark.space());
        assertEquals(Direction.UP, redMark.face());
        assertEquals(3, redMark.region());
        assertFalse(redMark.lit());
        Mark blueMark = marks.stream().filter(mark -> mark.variant().color() == DyeColor.BLUE).findFirst().orElseThrow();
        assertEquals(new BlockPos(37, -13, -41), blueMark.space());
        assertEquals(Direction.NORTH, blueMark.face());
        assertEquals(0, blueMark.region());
        assertTrue(blueMark.variant().glow());
        assertTrue(blueMark.lit());
    }

    private static int index(int x, int y, int z) {
        return (y << 8) | (z << 4) | x;
    }
}
