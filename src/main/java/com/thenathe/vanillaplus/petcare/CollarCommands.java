package com.thenathe.vanillaplus.petcare;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;

/**
 * {@code /collar}, for every player: {@code list} shows your pets waiting to come back and where they fell;
 * {@code replace <number>} gives you a new collar for one of them, for a collar that was lost, and the old one stops
 * working. Replacing can never bring a pet back twice: every copy points at the same record, and only the newest
 * copy is accepted.
 */
final class CollarCommands {
    private CollarCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("collar")
                .executes(CollarCommands::list)
                .then(Commands.literal("list").executes(CollarCommands::list))
                .then(Commands.literal("replace").then(Commands.argument("number", IntegerArgument.integer(1))
                        .executes(CollarCommands::replace))));
    }

    private static boolean switchedOff(CommandSourceStack source) {
        if (ServerConfig.get().petCollars) {
            return false;
        }
        source.sendFailure(PetCollars.message("off", "Pet collars are switched off on this server."));
        return true;
    }

    private static int list(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        if (switchedOff(source)) {
            return 0;
        }
        List<FallenPet> waiting = FallenPets.get(source.getServer()).ownedBy(player.getUUID());
        if (waiting.isEmpty()) {
            source.sendSuccess(() -> gray(PetCollars.message("list_none", "None of your collared pets is waiting to come back.")), false);
            return 0;
        }
        source.sendSuccess(() -> gray(PetCollars.message("list_title", "Your pets waiting to come back:")), false);
        for (FallenPet fallen : waiting) {
            Component kind = BuiltInRegistries.ENTITY_TYPE.getOptional(fallen.type())
                    .map(type -> type.getDescription())
                    .orElse(Component.literal(fallen.type().toString()));
            source.sendSuccess(() -> gray(PetCollars.message("list_entry", "#%s %s (%s): fell at %s in %s",
                    fallen.id(), fallen.name(), kind, PetCollars.coordinates(fallen.pos()), PetCollars.dimensionName(fallen.dimension()))), false);
        }
        source.sendSuccess(() -> gray(PetCollars.message("list_hint", "Lost a collar? /collar replace <number> gives you a new one.")), false);
        return waiting.size();
    }

    private static int replace(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        if (switchedOff(source)) {
            return 0;
        }
        FallenPets fallenPets = FallenPets.get(source.getServer());
        FallenPet fallen = fallenPets.get(IntegerArgument.getInteger(context, "number"));
        if (fallen == null || !fallen.owner().equals(player.getUUID())) {
            source.sendFailure(PetCollars.message("replace_unknown", "You have no pet waiting with that number. /collar list shows them."));
            return 0;
        }
        FallenPet replaced = fallen.withCopy(fallen.copy() + 1).handedOver();
        fallenPets.put(replaced);
        player.getInventory().placeItemBackInInventory(CollarItems.forFallen(replaced, player.registryAccess()), Prediction.SERVER_ONLY);
        source.sendSuccess(() -> gray(PetCollars.message("replace_done", "Here's a new collar for %s. Its old collar no longer works.", fallen.name())), false);
        return 1;
    }

    private static Component gray(Component message) {
        return message.copy().withStyle(ChatFormatting.GRAY);
    }
}
