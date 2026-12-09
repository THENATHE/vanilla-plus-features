package com.thenathe.vanillaplus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.thenathe.vanillaplus.client.bars.CompactBars;
import com.thenathe.vanillaplus.client.bars.RidingBars;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Compact health and armour bars, and riding keeping the player's own bars. */
@Mixin(Hud.class)
abstract class HudBarsMixin {
    @Shadow
    private int tickCount;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "extractHearts", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$compactHearts(GuiGraphicsExtractor graphics, Player player, int xLeft, int yLineBase,
                                           int healthRowHeight, int heartOffsetIndex, float maxHealth, int currentHealth,
                                           int oldHealth, int absorption, boolean blink, CallbackInfo callback) {
        if (CompactBars.extractHearts(graphics, player, xLeft, yLineBase, heartOffsetIndex, maxHealth, currentHealth,
                absorption, blink, tickCount)) {
            callback.cancel();
        }
    }

    @Inject(method = "extractArmor", at = @At("HEAD"), cancellable = true)
    private static void vanillaPlus$compactArmor(GuiGraphicsExtractor graphics, Player player, int yLineBase, int numHealthRows,
                                                 int healthRowHeight, int xLeft, CallbackInfo callback) {
        // Vanilla's own position; Fabric moves the armour bar down to sit on the compact hearts.
        int y = yLineBase - (numHealthRows - 1) * healthRowHeight - 10;
        if (CompactBars.extractArmor(graphics, player, y, xLeft)) {
            callback.cancel();
        }
    }

    /** With riding keeping the bars, vanilla lays out food and air as if the mount had no hearts. */
    @ModifyExpressionValue(method = "extractPlayerHealth",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;getVehicleMaxHearts(Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int vanillaPlus$keepFoodWhileRiding(int vehicleHearts) {
        Player player = minecraft.player;
        return player != null && RidingBars.active(player) ? 0 : vehicleHearts;
    }

    /** The jump bar takes the experience bar's place only while a jump charges or cools down. */
    @ModifyExpressionValue(method = "nextContextualInfoState",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;jumpableVehicle()Lnet/minecraft/world/entity/PlayerRideableJumping;"))
    private PlayerRideableJumping vanillaPlus$keepExperienceWhileRiding(PlayerRideableJumping jumpable) {
        LocalPlayer player = minecraft.player;
        return jumpable != null && player != null && RidingBars.keepsExperienceBar(player) ? null : jumpable;
    }
}
