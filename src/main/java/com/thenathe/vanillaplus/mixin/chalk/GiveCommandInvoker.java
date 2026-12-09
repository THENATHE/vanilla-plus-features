package com.thenathe.vanillaplus.mixin.chalk;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.server.commands.GiveCommand;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Collection;

/** Vanilla's /give, so /chalk give fills inventories, drops the overflow and reports exactly as it does. */
@Mixin(GiveCommand.class)
public interface GiveCommandInvoker {
    @Invoker("giveItem")
    static int vanillaChalk$giveItem(CommandSourceStack source, ItemInput item, Collection<ServerPlayer> targets, int count)
            throws CommandSyntaxException {
        throw new AssertionError();
    }
}
