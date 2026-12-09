package com.thenathe.vanillaplus.trees;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /treefelling} shows the player's trigger; {@code /treefelling <unless_crouching|when_crouching|off>} picks
 * it. No permission is needed: each player only changes their own.
 */
public final class FellingCommand {
    private FellingCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> command = Commands.literal("treefelling").executes(FellingCommand::show);
        for (FellingTrigger trigger : FellingTrigger.values()) {
            command.then(Commands.literal(trigger.id()).executes(context -> choose(context, trigger)));
        }
        dispatcher.register(command);
    }

    private static int show(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!ServerConfig.get().treeFelling) {
            context.getSource().sendFailure(TreeFelling.message("disabled", "Tree felling is switched off on this server."));
            return 0;
        }
        FellingTrigger trigger = TreeFelling.triggerOf(player);
        context.getSource().sendSuccess(() -> Component.translatableWithFallback("vanilla_plus_features.tree_felling.current",
                "Tree felling: %s. Change it with /treefelling unless_crouching, when_crouching or off.", describe(trigger)), false);
        return 1;
    }

    private static int choose(CommandContext<CommandSourceStack> context, FellingTrigger trigger) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        TreeFelling.choose(player, trigger);
        context.getSource().sendSuccess(() -> Component.translatableWithFallback("vanilla_plus_features.tree_felling.chosen",
                "Tree felling set: %s.", describe(trigger)), false);
        if (!ServerConfig.get().treeFelling) {
            context.getSource().sendSuccess(() -> TreeFelling.message("disabled_saved",
                    "Tree felling is switched off on this server for now; your choice is saved for when it's back."), false);
        }
        return 1;
    }

    public static Component describe(FellingTrigger trigger) {
        return switch (trigger) {
            case UNLESS_CROUCHING -> TreeFelling.message("trigger.unless_crouching", "fell trees unless crouching");
            case WHEN_CROUCHING -> TreeFelling.message("trigger.when_crouching", "fell trees only while crouching");
            case OFF -> TreeFelling.message("trigger.off", "never fell trees");
        };
    }
}
