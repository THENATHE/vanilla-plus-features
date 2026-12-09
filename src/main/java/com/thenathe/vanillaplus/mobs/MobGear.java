package com.thenathe.vanillaplus.mobs;

import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.monster.zombie.RangedZombie;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * Armoured and armed mobs: zombies and skeletons, the mobs vanilla already dresses on spawn, wear armour and carry
 * better weapons more often. Only vanilla items, enchanted from vanilla's own list of mob-spawn enchantments, and
 * only into empty slots, so anything vanilla gave the mob stays.
 */
final class MobGear {
    /** Vanilla's chance to stop dressing after each piece: lower on Hard, so Hard mobs wear fuller sets. */
    static final double STOP_CHANCE_HARD = 0.1;
    static final double STOP_CHANCE = 0.25;
    /** The lowest enchanting cost used, as vanilla's own mob-spawn enchanting. */
    static final int MIN_ENCHANT_LEVEL = 5;
    static final double AXE_CHANCE = 0.4;

    private static final EquipmentSlot[] ARMOR_ORDER = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Item[][] ARMOR = {
            {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS},
            {Items.COPPER_HELMET, Items.COPPER_CHESTPLATE, Items.COPPER_LEGGINGS, Items.COPPER_BOOTS},
            {Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS},
            {Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS},
            {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS},
            {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS},
            {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS}};
    /** Weapons by the same tiers. Chainmail has no tools, so it takes iron's. */
    private static final Item[] SWORDS = {Items.STONE_SWORD, Items.COPPER_SWORD, Items.GOLDEN_SWORD, Items.IRON_SWORD,
            Items.IRON_SWORD, Items.DIAMOND_SWORD, Items.NETHERITE_SWORD};
    private static final Item[] AXES = {Items.STONE_AXE, Items.COPPER_AXE, Items.GOLDEN_AXE, Items.IRON_AXE,
            Items.IRON_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE};
    private static final List<Holder<Potion>> ARROW_POTIONS = List.of(Potions.SLOWNESS, Potions.WEAKNESS, Potions.POISON);

    private MobGear() {
    }

    /** Zombies and skeletons of every kind: the mobs whose spawning already hands out armour in vanilla. */
    static boolean canWear(Mob mob) {
        return mob instanceof Zombie || mob instanceof AbstractSkeleton;
    }

    static void equip(Mob mob, ServerLevelAccessor level, MobScaling.Factor factor, ServerConfig config) {
        RandomSource random = mob.getRandom();
        if (random.nextDouble() < factor.chance(config.mobArmorChance)) {
            int tier = GearTiers.roll(random::nextDouble, random.nextInt(GearTiers.STARTING_TIERS), config.mobGearCeiling, factor.total());
            dress(mob, level, tier, factor, config);
        }
        if (random.nextDouble() < factor.chance(config.mobWeaponChance)) {
            int tier = GearTiers.roll(random::nextDouble, random.nextInt(GearTiers.STARTING_TIERS), config.mobGearCeiling, factor.total());
            arm(mob, level, tier, factor, config);
        }
        if (mob.getType() == EntityTypes.SKELETON && mob.getOffhandItem().isEmpty()
                && random.nextDouble() < factor.chance(config.mobTippedArrowChance)) {
            // A skeleton shoots the arrow it holds in its off hand, as vanilla does for any mob with a bow.
            ItemStack arrow = PotionContents.createItemStack(Items.TIPPED_ARROW, ARROW_POTIONS.get(random.nextInt(ARROW_POTIONS.size())));
            put(mob, EquipmentSlot.OFFHAND, arrow, config);
        }
    }

    private static void dress(Mob mob, ServerLevelAccessor level, int tier, MobScaling.Factor factor, ServerConfig config) {
        RandomSource random = mob.getRandom();
        double stopChance = level.getDifficulty() == Difficulty.HARD ? STOP_CHANCE_HARD : STOP_CHANCE;
        for (int index = 0; index < ARMOR_ORDER.length; index++) {
            if (index > 0 && random.nextDouble() < stopChance) {
                break;
            }
            EquipmentSlot slot = ARMOR_ORDER[index];
            if (mob.getItemBySlot(slot).isEmpty()) {
                put(mob, slot, enchanted(new ItemStack(ARMOR[tier][index]), level, random, factor, config), config);
            }
        }
    }

    private static void arm(Mob mob, ServerLevelAccessor level, int tier, MobScaling.Factor factor, ServerConfig config) {
        RandomSource random = mob.getRandom();
        ItemStack held = mob.getMainHandItem();
        if (mob instanceof AbstractSkeleton && held.is(Items.BOW)) {
            // A skeleton keeps its bow; its better weapon is an enchanted one.
            ItemStack bow = enchantNow(held.copy(), level, random, config);
            put(mob, EquipmentSlot.MAINHAND, bow, config);
            return;
        }
        // Drowned and ranged zombies fight with what their own code gives them.
        if (mob instanceof Drowned || mob instanceof RangedZombie) {
            return;
        }
        boolean upgrade = held.isEmpty() || held.is(Items.STONE_SWORD) && mob.getType() == EntityTypes.WITHER_SKELETON;
        if (upgrade) {
            Item weapon = random.nextDouble() < AXE_CHANCE ? AXES[tier] : SWORDS[tier];
            put(mob, EquipmentSlot.MAINHAND, enchanted(new ItemStack(weapon), level, random, factor, config), config);
        }
    }

    private static ItemStack enchanted(ItemStack stack, ServerLevelAccessor level, RandomSource random, MobScaling.Factor factor,
                                       ServerConfig config) {
        if (random.nextDouble() < factor.chance(config.mobGearEnchantChance)) {
            return enchantNow(stack, level, random, config);
        }
        return stack;
    }

    private static ItemStack enchantNow(ItemStack stack, ServerLevelAccessor level, RandomSource random, ServerConfig config) {
        int cost = Mth.randomBetweenInclusive(random, MIN_ENCHANT_LEVEL, Math.max(MIN_ENCHANT_LEVEL, config.mobGearEnchantLevel));
        HolderSet<Enchantment> enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(EnchantmentTags.ON_MOB_SPAWN_EQUIPMENT);
        return EnchantmentHelper.enchantItem(random, stack, cost, enchantments.stream());
    }

    private static void put(Mob mob, EquipmentSlot slot, ItemStack stack, ServerConfig config) {
        mob.setItemSlot(slot, stack);
        mob.setDropChance(slot, (float) config.mobGearDropChance);
    }
}
