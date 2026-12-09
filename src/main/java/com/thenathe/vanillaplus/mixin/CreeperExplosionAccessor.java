package com.thenathe.vanillaplus.mixin;

import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Creeper.class)
public interface CreeperExplosionAccessor {
    @Accessor("explosionRadius")
    int vanillaPlus$explosionRadius();

    @Accessor("explosionRadius")
    void vanillaPlus$setExplosionRadius(int radius);
}
