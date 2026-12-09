package com.thenathe.vanillaplus.outposts;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.thenathe.vanillaplus.config.FeatureSwitches;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.Comparator;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * {@code /vpf outposts ...}, for operators (level 2): the nearest outpost's progress, clearing it by hand, and the
 * only way a cleared outpost ever comes back.
 */
final class OutpostCommands {
    /** How far {@code nearest} looks for an outpost, in loaded chunks only. */
    private static final int NEAREST_SEARCH_RADIUS = 128;

    private OutpostCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("vpf").then(Commands.literal("outposts")
                .requires(FeatureSwitches.commandRequirement(() -> ServerConfig.get().clearableOutposts, PermissionLevel.GAMEMASTERS))
                .then(Commands.literal("nearest").executes(OutpostCommands::nearest))
                .then(Commands.literal("list").executes(OutpostCommands::list))
                .then(Commands.literal("reset").then(Commands.literal("nearest").executes(context -> setCleared(context, false))))
                .then(Commands.literal("clear").then(Commands.literal("nearest").executes(context -> setCleared(context, true))))));
    }

    private static int nearest(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        StructureStart start = nearestStart(source);
        if (start == null) {
            source.sendFailure(noneNearby());
            return 0;
        }
        OutpostData.Outpost outpost = record(source.getLevel(), start);
        source.sendSuccess(() -> describe(outpost), false);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<OutpostData.Outpost> known = ClearableOutposts.data(source.getLevel()).all().stream().toList();
        if (known.isEmpty()) {
            source.sendSuccess(() -> Component.translatableWithFallback("vanilla_plus_features.outposts.list_empty",
                    "No outpost in this dimension has lost a pillager yet."), false);
            return 0;
        }
        for (OutpostData.Outpost outpost : known) {
            source.sendSuccess(() -> describe(outpost), false);
        }
        return known.size();
    }

    private static int setCleared(CommandContext<CommandSourceStack> context, boolean cleared) {
        CommandSourceStack source = context.getSource();
        StructureStart start = nearestStart(source);
        if (start == null) {
            source.sendFailure(noneNearby());
            return 0;
        }
        OutpostData.Outpost outpost = record(source.getLevel(), start);
        ClearableOutposts.data(source.getLevel()).setCleared(outpost, cleared);
        BlockPos center = outpost.box().getCenter();
        source.sendSuccess(() -> cleared
                ? Component.translatableWithFallback("vanilla_plus_features.outposts.marked_cleared",
                        "The outpost at %s, %s is now cleared.", center.getX(), center.getZ())
                : Component.translatableWithFallback("vanilla_plus_features.outposts.reset",
                        "The outpost at %s, %s spawns pillagers again, and its count starts over.", center.getX(), center.getZ()), true);
        return 1;
    }

    private static StructureStart nearestStart(CommandSourceStack source) {
        BlockPos here = BlockPos.containing(source.getPosition());
        return ClearableOutposts.outpostsNear(source.getLevel(), here, NEAREST_SEARCH_RADIUS).stream()
                .min(Comparator.comparingDouble(start -> ClearableOutposts.horizontalDistance(start.getBoundingBox(), here)))
                .orElse(null);
    }

    private static OutpostData.Outpost record(ServerLevel level, StructureStart start) {
        return ClearableOutposts.data(level).get(ClearableOutposts.structureId(level, start.getStructure()), start.getChunkPos(),
                start.getBoundingBox());
    }

    private static Component describe(OutpostData.Outpost outpost) {
        BoundingBox box = outpost.box();
        BlockPos center = box.getCenter();
        if (outpost.cleared()) {
            return Component.translatableWithFallback("vanilla_plus_features.outposts.describe_cleared",
                    "Outpost at %s, %s: cleared", center.getX(), center.getZ());
        }
        return Component.translatableWithFallback("vanilla_plus_features.outposts.describe",
                "Outpost at %s, %s: %s of %s pillagers defeated", center.getX(), center.getZ(), outpost.kills(),
                ServerConfig.get().outpostKillsNeeded);
    }

    private static Component noneNearby() {
        return Component.translatableWithFallback("vanilla_plus_features.outposts.none_nearby",
                "There is no pillager outpost within %s blocks.", NEAREST_SEARCH_RADIUS);
    }
}
