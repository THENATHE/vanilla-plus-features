package com.thenathe.vanillaplus.chalk.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.thenathe.vanillaplus.chalk.Chalk;
import com.thenathe.vanillaplus.chalk.item.ChalkItems;
import com.thenathe.vanillaplus.chalk.item.ChalkVariant;
import com.thenathe.vanillaplus.config.FeatureSwitches;
import com.thenathe.vanillaplus.mixin.chalk.GiveCommandInvoker;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;

/**
 * {@code /chalk give <targets> <color> [glow] [count]}, for operators (level 2, like /give).
 *
 * <p>Every argument uses a type vanilla clients already know, and the color suggestions are asked of
 * the server, so players without the mod get the command and its tab completion too. Chalk stacks to
 * one, so a count gives that many separate sticks; vanilla's /give does the rest, including its limit
 * of 100 stacks (here, 100 sticks) per player. While chalk is switched off the command is hidden.
 */
public final class ChalkCommand {
    private static final DynamicCommandExceptionType UNKNOWN_COLOR = new DynamicCommandExceptionType(
            color -> Component.translatableEscape("argument.color.invalid", color));

    private ChalkCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext context,
                                Commands.CommandSelection selection) {
        dispatcher.register(Commands.literal("chalk")
                .requires(FeatureSwitches.commandRequirement(Chalk::enabled, PermissionLevel.GAMEMASTERS))
                .then(Commands.literal("give")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("color", StringArgument.word())
                                        .suggests(SuggestionProviders.serverOnly((server, command, builder) -> SuggestionContext.suggest(
                                                Arrays.stream(DyeColor.values()).map(DyeColor::getSerializedName), builder)))
                                        .executes(command -> give(command, false, 1))
                                        .then(Commands.argument("glow", BooleanArgument.bool())
                                                .executes(command -> give(command, BooleanArgument.getBool(command, "glow"), 1))
                                                .then(Commands.argument("count", IntegerArgument.integer(1))
                                                        .executes(command -> give(command, BooleanArgument.getBool(command, "glow"),
                                                                IntegerArgument.getInteger(command, "count")))))))));
    }

    private static int give(CommandContext<CommandSourceStack> command, boolean glow, int count) throws CommandSyntaxException {
        String colorName = StringArgument.getString(command, "color");
        DyeColor color = DyeColor.byName(colorName, null);
        if (color == null) {
            throw UNKNOWN_COLOR.create(colorName);
        }
        // The same stack crafting and the creative menu produce, handed over as a component patch.
        ItemStack chalk = ChalkItems.create(new ChalkVariant(color, glow));
        ItemInput item = new ItemInput(chalk.typeHolder(), chalk.getComponentsPatch());
        return GiveCommandInvoker.vanillaChalk$giveItem(command.getSource(), item,
                EntityArgument.getPlayers(command, "targets"), count);
    }
}
