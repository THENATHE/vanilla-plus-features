package com.thenathe.vanillaplus.mixin.protection;
import net.minecraft.world.Container;
import net.minecraft.world.CompoundContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(CompoundContainer.class)
public interface CompoundContainerAccessor {
    @Accessor("container1") Container preciousStones$first();
    @Accessor("container2") Container preciousStones$second();
}
