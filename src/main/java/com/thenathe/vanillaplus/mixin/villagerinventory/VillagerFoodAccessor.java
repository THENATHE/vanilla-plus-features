package com.thenathe.vanillaplus.mixin.villagerinventory;

import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The food a villager has already eaten, which counts toward breeding with the food it carries. */
@Mixin(Villager.class)
public interface VillagerFoodAccessor {
    @Accessor("foodLevel")
    int vanillaPlus$foodLevel();
}
