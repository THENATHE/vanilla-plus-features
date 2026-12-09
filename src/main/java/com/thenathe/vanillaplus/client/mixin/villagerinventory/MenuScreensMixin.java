package com.thenathe.vanillaplus.client.mixin.villagerinventory;

import com.thenathe.vanillaplus.client.villagerinventory.VillagerInventoryClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets a villager's inventory open in this mod's screen instead of the plain one-row chest screen. */
@Mixin(MenuScreens.class)
public abstract class MenuScreensMixin {
    @Inject(method = "create", at = @At("HEAD"), cancellable = true)
    private static void vanillaPlus$openVillagerScreen(MenuType<?> type, Minecraft minecraft, int containerId, Component title,
                                                       CallbackInfo callback) {
        if (VillagerInventoryClient.openScreen(type, minecraft, containerId, title)) {
            callback.cancel();
        }
    }
}
