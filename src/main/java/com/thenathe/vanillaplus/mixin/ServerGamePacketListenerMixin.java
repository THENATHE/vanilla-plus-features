package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.portable.OpenHints;
import com.thenathe.vanillaplus.portable.PortableOpening;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMixin {
    @Shadow public ServerPlayer player;
    @Unique private AbstractContainerMenu vanillaPlus$closingMenu;

    /** A right-click open waits until the click packet is fully handled, then opens the box. */
    @Inject(method = "handleContainerClick", at = @At("RETURN"))
    private void vanillaPlus$openAfterClick(ServerboundContainerClickPacket packet, CallbackInfo callback) {
        PortableOpening.runPendingOpen(player);
    }

    @Inject(method = "handleContainerClose", at = @At("HEAD"))
    private void vanillaPlus$noteClosingMenu(ServerboundContainerClosePacket packet, CallbackInfo callback) {
        vanillaPlus$closingMenu = player.containerMenu;
    }

    /** The player closed an opened box themselves: go back to the chest or box it came from. */
    @Inject(method = "handleContainerClose", at = @At("RETURN"))
    private void vanillaPlus$returnToParent(ServerboundContainerClosePacket packet, CallbackInfo callback) {
        AbstractContainerMenu closed = vanillaPlus$closingMenu;
        vanillaPlus$closingMenu = null;
        if (closed != null) {
            PortableOpening.afterClientClose(player, closed);
        }
    }

    /** A creative client sends whole items back; take off any open hint it was shown. */
    @ModifyVariable(method = "handleSetCreativeModeSlot", at = @At("STORE"), ordinal = 0)
    private ItemStack vanillaPlus$stripOpenHint(ItemStack stack) {
        return OpenHints.strip(stack);
    }
}
