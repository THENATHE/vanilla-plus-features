package com.thenathe.vanillaplus.mobs;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;

/**
 * {@code /vpf difficulty}, for operators: the harder-mobs factor where the command runs, what it is made of, and the
 * chances it gives each feature there.
 */
final class MobDifficultyCommand {
    private MobDifficultyCommand() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("vpf")
                .then(Commands.literal("difficulty").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .executes(MobDifficultyCommand::show)));
    }

    private static int show(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        BlockPos pos = BlockPos.containing(source.getPosition());
        ServerConfig config = ServerConfig.get();
        MobScaling.Factor factor = MobScaling.at(level, pos);

        source.sendSuccess(() -> message("title", "Harder mobs here: factor %s", number(factor.total())).withStyle(ChatFormatting.GOLD), false);
        if (!config.mobScaling) {
            source.sendSuccess(() -> message("scaling_off", "Difficulty scaling is off, so only the game's difficulty counts."), false);
        }
        source.sendSuccess(() -> message("distance", "Distance: %s blocks from the world spawn, +%s",
                whole(factor.distance()), number(factor.distanceBonus())), false);
        source.sendSuccess(() -> message("depth", "Depth: %s blocks below sea level, +%s",
                whole(Math.max(0, factor.depth())), number(factor.depthBonus())), false);
        source.sendSuccess(() -> message("age", "World age: %s days, +%s", whole(factor.days()), number(factor.ageBonus())), false);
        source.sendSuccess(() -> message("weight", "Difficulty %s weighs every chance and bonus by %s",
                level.getDifficulty().getDisplayName(), number(factor.weight())), false);
        source.sendSuccess(() -> message("chances", "Chances here: armour %s, weapon %s, elite %s, pack %s",
                percent(config.mobGear ? factor.chance(config.mobArmorChance) : 0),
                percent(config.mobGear ? factor.chance(config.mobWeaponChance) : 0),
                percent(config.eliteMobs ? factor.chance(config.eliteChance) : 0),
                percent(config.mobPacks ? factor.chance(config.mobPackChance) : 0)), false);
        source.sendSuccess(() -> message("leaders", "Pack leaders: %s", MobPacks.auraReport()), false);
        return 1;
    }

    private static MutableComponent message(String key, String fallback, Object... arguments) {
        return Component.translatableWithFallback("vanilla_plus_features.mob_difficulty." + key, fallback, arguments)
                .withStyle(ChatFormatting.GRAY);
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String whole(double value) {
        return String.format(Locale.ROOT, "%,d", Math.round(value));
    }

    private static String percent(double chance) {
        return String.format(Locale.ROOT, "%.1f%%", chance * 100);
    }
}
