package com.thenathe.vanillaplus.features;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantments;

/** Whoever wears boots with Feather Falling, at any level, lands on farmland without turning it to dirt. */
public final class CropTrampling {
    private CropTrampling() {
    }

    public static boolean isPrevented(Entity entity) {
        return TemperTakeover.Feature.SAVE_CROPS.isActive() && entity instanceof LivingEntity wearer
                && wearer.getItemBySlot(EquipmentSlot.FEET).getEnchantments().keySet().stream()
                        .anyMatch(enchantment -> enchantment.is(Enchantments.FEATHER_FALLING));
    }
}
