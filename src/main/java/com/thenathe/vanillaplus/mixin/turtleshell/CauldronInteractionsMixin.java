package com.thenathe.vanillaplus.mixin.turtleshell;

import com.thenathe.vanillaplus.features.TurtleShellBox;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteractions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A Turtle Shell Box has no dye to wash off: a cauldron leaves the box and its water as they are, and says why. */
@Mixin(CauldronInteractions.class)
public abstract class CauldronInteractionsMixin {
    @Inject(method = "shulkerBoxInteraction", at = @At("HEAD"), cancellable = true)
    private static void vanillaPlus$keepTurtleShellBoxes(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, ItemStack itemInHand, CallbackInfoReturnable<InteractionResult> callback) {
        if (!TurtleShellBox.isTurtleShellBox(itemInHand)) {
            return;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.translatableWithFallback("vanilla_plus_features.turtle_shell_box.not_washed",
                    "A Turtle Shell Box can't be washed or dyed."));
        }
        // Consumed, or the click would go on to place the box against the cauldron.
        callback.setReturnValue(InteractionResult.CONSUME);
    }
}
