package com.thenathe.vanillaplus.chalk.legacy;

import com.thenathe.vanillaplus.chalk.item.ChalkVariant;
import com.thenathe.vanillaplus.chalk.mark.ChunkMarks;
import com.thenathe.vanillaplus.chalk.mark.Mark;
import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Converts original Chalk mark blocks in a saved chunk before Minecraft reads it. Left alone, the
 * game would turn every unknown {@code chalk:} block into air and the marks would be lost.
 *
 * <p>Each mark block's palette entry becomes air (or a light block for glow marks, when lights are
 * on), and the mark itself is written into the chunk's Vanilla Chalk attachment data, which the Fabric
 * API reads a moment later. The chunk tag is changed in place; it is saved in the new form the next
 * time the chunk is saved, and converting it again before then gives the same result.
 */
public final class LegacyChunkUpgrade {
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    private static final String ATTACHMENTS_KEY = "fabric:attachments";
    private static final String MARKS_KEY = "vanilla_chalk:marks";
    private static final int SECTION_BLOCKS = 16 * 16 * 16;
    private static final AtomicInteger CONVERTED_MARKS = new AtomicInteger();

    private LegacyChunkUpgrade() {
    }

    public static int convertedMarks() {
        return CONVERTED_MARKS.get();
    }

    public static void upgrade(CompoundTag chunk) {
        ListTag sections = chunk.getListOrEmpty("sections");
        if (sections.isEmpty() || !mentionsChalk(sections)) {
            return;
        }
        int chunkX = chunk.getIntOr("xPos", 0);
        int chunkZ = chunk.getIntOr("zPos", 0);
        List<Mark> marks = new ArrayList<>();
        for (int i = 0; i < sections.size(); i++) {
            CompoundTag section = sections.getCompound(i).orElse(null);
            if (section != null) {
                upgradeSection(section, chunkX, chunkZ, marks);
            }
        }
        if (marks.isEmpty()) {
            return;
        }
        storeMarks(chunk, marks);
        refreshDerivedData(chunk, marks);
        CONVERTED_MARKS.addAndGet(marks.size());
        LOGGER.info("Converted {} Chalk mark(s) in chunk [{}, {}] to Vanilla Chalk marks", marks.size(), chunkX, chunkZ);
    }

    /** A cheap first look, so chunks without Chalk blocks cost one pass over their palettes. */
    private static boolean mentionsChalk(ListTag sections) {
        for (int i = 0; i < sections.size(); i++) {
            CompoundTag states = sections.getCompound(i).flatMap(section -> section.getCompound("block_states")).orElse(null);
            if (states == null) {
                continue;
            }
            ListTag palette = states.getListOrEmpty("palette");
            for (int entry = 0; entry < palette.size(); entry++) {
                if (blockName(palette.get(entry)).startsWith(LegacyChalk.NAMESPACE)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void upgradeSection(CompoundTag section, int chunkX, int chunkZ, List<Mark> marks) {
        CompoundTag states = section.getCompound("block_states").orElse(null);
        if (states == null) {
            return;
        }
        ListTag palette = states.getListOrEmpty("palette");
        LegacyMark[] legacy = new LegacyMark[palette.size()];
        boolean any = false;
        for (int index = 0; index < palette.size(); index++) {
            LegacyMark mark = LegacyMark.read(palette.get(index));
            if (mark != null) {
                legacy[index] = mark;
                palette.set(index, mark.replacementBlock());
                any = true;
            }
        }
        if (!any) {
            return;
        }

        int sectionY = section.getByteOr("Y", (byte) 0);
        BlockPos origin = new BlockPos(SectionPos.sectionToBlockCoord(chunkX), SectionPos.sectionToBlockCoord(sectionY),
                SectionPos.sectionToBlockCoord(chunkZ));
        if (palette.size() == 1) {
            // The whole section is one state; unlikely for marks, but handled all the same.
            for (int index = 0; index < SECTION_BLOCKS; index++) {
                marks.add(legacy[0].toMark(positionOf(origin, index)));
            }
            return;
        }
        long[] data = states.getLongArray("data").orElse(null);
        if (data == null) {
            LOGGER.warn("Chalk marks in chunk [{}, {}] section {} have no block data; they can't be placed", chunkX, chunkZ, sectionY);
            return;
        }
        // Block palettes are stored with at least four bits per entry (Strategy.createForBlockStates).
        int bits = Math.max(4, Mth.ceillog2(palette.size()));
        SimpleBitStorage storage = new SimpleBitStorage(bits, SECTION_BLOCKS, data);
        for (int index = 0; index < SECTION_BLOCKS; index++) {
            int paletteIndex = storage.get(index);
            if (paletteIndex < legacy.length && legacy[paletteIndex] != null) {
                marks.add(legacy[paletteIndex].toMark(positionOf(origin, index)));
            }
        }
    }

    /**
     * The block ID of a palette entry. Minecraft 26 saves a state without properties as a bare string
     * and any other state as a compound with "id" and "properties"; older saves used "Name" and
     * "Properties", which are read too.
     */
    private static String blockName(Tag entry) {
        if (entry instanceof StringTag(String name)) {
            return name;
        }
        if (entry instanceof CompoundTag compound) {
            return compound.getString("id").or(() -> compound.getString("Name")).orElse("");
        }
        return "";
    }

    /** Block index within a section: x fastest, then z, then y. */
    private static BlockPos positionOf(BlockPos origin, int index) {
        return origin.offset(index & 15, (index >> 8) & 15, (index >> 4) & 15);
    }

    /**
     * The saved light and surface heightmap were worked out with the old mark blocks in place. Dropping
     * them makes the game work them out again on load, so new light blocks shine straight away.
     */
    private static void refreshDerivedData(CompoundTag chunk, List<Mark> converted) {
        chunk.getCompound("Heightmaps").ifPresent(heightmaps -> heightmaps.remove("WORLD_SURFACE"));
        if (converted.stream().anyMatch(Mark::lit)) {
            chunk.putBoolean("isLightOn", false);
        }
    }

    private static void storeMarks(CompoundTag chunk, List<Mark> converted) {
        CompoundTag attachments = chunk.getCompound(ATTACHMENTS_KEY).orElseGet(CompoundTag::new);
        List<Mark> all = new ArrayList<>();
        Tag existing = attachments.get(MARKS_KEY);
        if (existing != null) {
            ChunkMarks.CODEC.parse(NbtOps.INSTANCE, existing)
                    .resultOrPartial(error -> LOGGER.warn("Couldn't read existing Vanilla Chalk marks while converting: {}", error))
                    .ifPresent(marks -> all.addAll(marks.all()));
        }
        all.addAll(converted);
        ChunkMarks.CODEC.encodeStart(NbtOps.INSTANCE, new ChunkMarks(all))
                .resultOrPartial(error -> LOGGER.error("Couldn't store converted Chalk marks: {}", error))
                .ifPresent(tag -> {
                    attachments.put(MARKS_KEY, tag);
                    chunk.put(ATTACHMENTS_KEY, attachments);
                });
    }

    /** One original mark block state: its color, the face it's on and the clicked region. */
    private record LegacyMark(ChalkVariant variant, Direction face, int region, boolean lit) {
        /**
         * Reads a palette entry, or returns null if it isn't a Chalk mark. A state whose properties are
         * all at their defaults is saved as a bare string; Chalk's defaults are facing north and
         * orientation 0.
         */
        static LegacyMark read(Tag entry) {
            ChalkVariant variant = LegacyChalk.markVariant(blockName(entry));
            if (variant == null) {
                return null;
            }
            CompoundTag properties = entry instanceof CompoundTag compound
                    ? compound.getCompound("properties").or(() -> compound.getCompound("Properties")).orElseGet(CompoundTag::new)
                    : new CompoundTag();
            Direction face = Direction.byName(properties.getStringOr("facing", "north"));
            if (face == null) {
                face = Direction.NORTH;
            }
            int region;
            try {
                region = Math.clamp(Integer.parseInt(properties.getStringOr("orientation", "0")), 0, 8);
            } catch (NumberFormatException exception) {
                region = 0;
            }
            return new LegacyMark(variant, face, region, variant.glow() && ServerConfig.get().chalkGlowLight);
        }

        /** The palette entry that takes the mark block's place, in the form Minecraft 26 saves. */
        Tag replacementBlock() {
            if (!lit) {
                return StringTag.valueOf("minecraft:air");
            }
            CompoundTag block = new CompoundTag();
            block.putString("id", "minecraft:light");
            CompoundTag properties = new CompoundTag();
            properties.putString("level", Integer.toString(ServerConfig.get().chalkGlowLightLevel));
            properties.putString("waterlogged", "false");
            block.put("properties", properties);
            return block;
        }

        Mark toMark(BlockPos space) {
            return new Mark(space, face, variant, region, lit);
        }
    }
}
