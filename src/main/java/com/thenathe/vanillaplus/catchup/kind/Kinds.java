package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Every kind of thing that catches up, and which of them the settings have on. A new kind is a class implementing
 * {@link BlockKind}, {@link BlockEntityKind} or {@link MobKind}, a line here and a setting.
 *
 * <p>Only the game's own blocks, block entities and animals are covered. Another mod's crop may look like a vanilla
 * one in code yet grow by rules of its own, so it is left as it is rather than grown by the wrong ones.
 */
public final class Kinds {
    private static final String VANILLA = "minecraft";

    private static final List<BlockKind> BLOCKS = List.of(
            new Crops(), new PitcherPlants(), new Stems(), new Saplings(), new SugarCane(), new Cactus(), new Bamboo(),
            new Cocoa(), new SweetBerries(), new NetherWart());
    private static final List<BlockEntityKind> BLOCK_ENTITIES = List.of(new Furnaces());
    /** Grazing comes first: it needs a lamb's age from before growing up moves it on. */
    private static final List<MobKind> MOBS = List.of(new SheepGrazing(), new GrowingUp());

    private final Map<Block, BlockKind> byBlock = new IdentityHashMap<>();
    private final List<BlockEntityKind> blockEntities;
    private final List<MobKind> mobs;

    private Kinds(ServerConfig config, boolean leavePlants) {
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!isVanilla(BuiltInRegistries.BLOCK.getKey(block))) {
                continue;
            }
            for (BlockKind kind : BLOCKS) {
                if (kind.covers(block)) {
                    if (kind.isEnabled(config) && !(leavePlants && kind.isPlant())) {
                        byBlock.put(block, kind);
                    }
                    break;
                }
            }
        }
        blockEntities = BLOCK_ENTITIES.stream().filter(kind -> kind.isEnabled(config)).toList();
        mobs = MOBS.stream().filter(kind -> kind.isEnabled(config)).toList();
    }

    /**
     * The kinds switched on in {@code config}.
     *
     * @param leavePlants true when another mod catches plants up itself
     */
    public static Kinds enabled(ServerConfig config, boolean leavePlants) {
        return new Kinds(config, leavePlants);
    }

    public BlockKind forBlock(Block block) {
        return byBlock.get(block);
    }

    public boolean covers(BlockState state) {
        return byBlock.containsKey(state.getBlock());
    }

    public boolean hasBlocks() {
        return !byBlock.isEmpty();
    }

    public boolean hasBlockEntities() {
        return !blockEntities.isEmpty();
    }

    public BlockEntityKind forBlockEntity(BlockEntity blockEntity) {
        if (!isVanilla(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(blockEntity.getType()))) {
            return null;
        }
        for (BlockEntityKind kind : blockEntities) {
            if (kind.covers(blockEntity)) {
                return kind;
            }
        }
        return null;
    }

    public boolean hasMobs() {
        return !mobs.isEmpty();
    }

    /** The kinds that apply to this animal, in the order they must run. */
    public List<MobKind> forMob(AgeableMob mob) {
        if (!isVanilla(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()))) {
            return List.of();
        }
        return mobs.stream().filter(kind -> kind.covers(mob)).toList();
    }

    private static boolean isVanilla(Identifier key) {
        return key != null && key.getNamespace().equals(VANILLA);
    }
}
