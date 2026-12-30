package com.thenathe.vanillaplus.mixin.turtleshell;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.thenathe.vanillaplus.features.TurtleShellBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A placed Turtle Shell Box opens under its own name, unless it was renamed. */
@Mixin(ShulkerBoxBlockEntity.class)
public abstract class ShulkerBoxBlockEntityMixin {
    @ModifyReturnValue(method = "getDefaultName", at = @At("RETURN"))
    private Component vanillaPlus$turtleShellBoxName(Component name) {
        return TurtleShellBox.isTurtleShellBox((ShulkerBoxBlockEntity) (Object) this) ? TurtleShellBox.name() : name;
    }
}
