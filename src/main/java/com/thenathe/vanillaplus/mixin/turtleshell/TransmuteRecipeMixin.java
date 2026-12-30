package com.thenathe.vanillaplus.mixin.turtleshell;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.thenathe.vanillaplus.features.TurtleShellBox;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.TransmuteRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A Turtle Shell Box can't be dyed. The game's dye recipes swap the item and keep its data, which would make an
 * ordinary shulker box of another colour, without any shulker shells, still named and drawn as a Turtle Shell Box.
 */
@Mixin(TransmuteRecipe.class)
public abstract class TransmuteRecipeMixin {
    @ModifyReturnValue(method = "matches(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Z", at = @At("RETURN"))
    private boolean vanillaPlus$keepTurtleShellBoxes(boolean matches, @Local(argsOnly = true) CraftingInput input) {
        return matches && input.items().stream().noneMatch(TurtleShellBox::isTurtleShellBox);
    }
}
