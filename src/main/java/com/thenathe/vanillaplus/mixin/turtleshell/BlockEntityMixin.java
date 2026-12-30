package com.thenathe.vanillaplus.mixin.turtleshell;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.thenathe.vanillaplus.features.TurtleShellBox;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Tells clients which placed shulker boxes are Turtle Shell Boxes. This hooks the base methods, which shulker boxes
 * don't override, so a mod that sends more about shulker boxes still can.
 */
@Mixin(BlockEntity.class)
public abstract class BlockEntityMixin {
    @ModifyReturnValue(method = "getUpdatePacket", at = @At("RETURN"))
    private Packet<ClientGamePacketListener> vanillaPlus$sendTurtleShellBox(Packet<ClientGamePacketListener> packet) {
        BlockEntity self = (BlockEntity) (Object) this;
        return packet == null && TurtleShellBox.isTurtleShellBox(self) ? ClientboundBlockEntityDataPacket.create(self) : packet;
    }

    @ModifyReturnValue(method = "getUpdateTag", at = @At("RETURN"))
    private CompoundTag vanillaPlus$describeTurtleShellBox(CompoundTag tag) {
        return tag.isEmpty() && TurtleShellBox.isTurtleShellBox((BlockEntity) (Object) this) ? TurtleShellBox.clientData() : tag;
    }
}
