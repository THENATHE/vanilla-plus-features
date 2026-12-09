package com.thenathe.vanillaplus.mobcounts;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.thenathe.vanillaplus.config.FeatureSwitches;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.mixin.mobcounts.SpawnStateAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /vpf mobcounts}, for operators: per category, the mobs counted near the caller against the count, and the
 * dimension's total against vanilla's global cap or, in per-player mode, the ceiling.
 */
final class MobCountCommand {
    /** Vanilla's spawning range around a player, measured to chunk centres. */
    private static final double SPAWN_RANGE = NaturalSpawner.SPAWN_DISTANCE_BLOCK;
    /** Vanilla divides by the 17 × 17 chunks around one player to turn a count into its global cap. */
    private static final int CHUNKS_PER_PLAYER_AREA = 17 * 17;

    private MobCountCommand() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("vpf").then(Commands.literal("mobcounts")
                .requires(FeatureSwitches.commandRequirement(() -> ServerConfig.get().mobCounts, PermissionLevel.GAMEMASTERS))
                .executes(MobCountCommand::show)));
    }

    private static int show(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        NaturalSpawner.SpawnState state = level.getChunkSource().getLastSpawnState();
        boolean perPlayer = MobCounts.perPlayerMode();
        int sharing = MobCounts.sharingPlayers(level.players(), ServerConfig.get());
        source.sendSuccess(() -> Component.translatableWithFallback(
                perPlayer ? "vanilla_plus_features.mob_counts.header_per_player" : "vanilla_plus_features.mob_counts.header_vanilla",
                perPlayer ? "Mob counts, per-player mode (%s players share the ceiling):" : "Mob counts, vanilla mode:",
                sharing).withStyle(ChatFormatting.GOLD), false);

        for (MobCategory category : MobCategory.values()) {
            if (category == MobCategory.MISC) {
                continue;
            }
            int count = category.getMaxInstancesPerChunk();
            int nearCaller = mobsNear(level, source.getPosition(), category);
            int dimensionTotal;
            int dimensionLimit;
            if (state == null) {
                dimensionTotal = 0;
                dimensionLimit = 0;
            } else if (perPlayer) {
                dimensionTotal = ((NearPlayerMobs) ((SpawnStateAccessor) state).vanillaPlus$localMobCapCalculator())
                        .vanillaPlus$mobsNearPlayers(category);
                dimensionLimit = ServerConfig.get().spawnCeiling ? MobCounts.ceiling(count, sharing) : -1;
            } else {
                dimensionTotal = state.getMobCategoryCounts().getInt(category);
                dimensionLimit = count * state.getSpawnableChunkCount() / CHUNKS_PER_PLAYER_AREA;
            }
            Component line = Component.translatableWithFallback("vanilla_plus_features.mob_counts.line",
                    "%s: %s near you of %s; %s in this dimension of %s", category.getDebugName(), nearCaller, count,
                    dimensionTotal, dimensionLimit < 0 ? "no ceiling" : Integer.toString(dimensionLimit));
            source.sendSuccess(() -> line, false);
        }
        return 1;
    }

    /** Counted as vanilla counts a player's mobs: non-persistent mobs whose chunk centre is within 128 blocks. */
    private static int mobsNear(ServerLevel level, Vec3 position, MobCategory category) {
        AABB area = AABB.ofSize(position, SPAWN_RANGE * 2 + 32, level.getHeight() * 2.0, SPAWN_RANGE * 2 + 32);
        int count = 0;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, area, mob -> mob.getType().getCategory() == category
                && !mob.isPersistenceRequired() && !mob.requiresCustomPersistence())) {
            ChunkPos chunk = mob.chunkPosition();
            double dx = chunk.getMiddleBlockX() - position.x;
            double dz = chunk.getMiddleBlockZ() - position.z;
            if (dx * dx + dz * dz < SPAWN_RANGE * SPAWN_RANGE) {
                count++;
            }
        }
        return count;
    }
}
