package com.thenathe.vanillaplus.catchup;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.thenathe.vanillaplus.config.FeatureSwitches;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.PermissionLevel;

/** {@code /vpf catchup stats}: for operators, what Time keeps passing has queued and what it has cost lately. */
final class CatchUpCommands {
    private CatchUpCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // Only this branch is limited, so other /vpf commands can sit beside it. Like the other features'
        // commands it is there only while the feature is on.
        dispatcher.register(Commands.literal("vpf")
                .then(Commands.literal("catchup")
                        .requires(FeatureSwitches.commandRequirement(() -> ServerConfig.get().catchUp, PermissionLevel.GAMEMASTERS))
                        .then(Commands.literal("stats").executes(CatchUpCommands::stats))));
    }

    private static int stats(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!CatchUp.isActive()) {
            source.sendSuccess(() -> message("off", "Time keeps passing is off."), false);
            return 0;
        }
        CatchUpStats stats = CatchUp.stats;
        source.sendSuccess(() -> message("queued", "Waiting to catch up: %s chunks and %s animals.",
                CatchUp.queuedChunks(), CatchUp.queuedMobs()), false);
        source.sendSuccess(() -> message("cost", "Time spent over the last %s busy ticks: %s ms on average, %s ms at most.",
                stats.ticksMeasured(), millis(stats.averageMillis()), millis(stats.mostMillis())), false);
        source.sendSuccess(() -> message("done", "Caught up since the server started: %s chunks and %s animals.",
                stats.chunksDone(), stats.mobsDone()), false);
        source.sendSuccess(() -> message("longest", "Longest single step: %s ms (%s).",
                millis(stats.longestStepMillis()), stats.longestStep()), false);
        return 1;
    }

    private static String millis(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static Component message(String key, String fallback, Object... arguments) {
        return Component.translatableWithFallback("vanilla_plus_features.catch_up." + key, fallback, arguments)
                .withStyle(ChatFormatting.GRAY);
    }
}
