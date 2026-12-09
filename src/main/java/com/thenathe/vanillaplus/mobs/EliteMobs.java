package com.thenathe.vanillaplus.mobs;

import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.mixin.CreeperExplosionAccessor;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;

/**
 * Elite mobs: a rare, stronger version of a common hostile mob, in the style of vanilla's leader zombie. Everything
 * an elite has is ordinary vanilla data on the mob: attribute modifiers for health, damage and size, an entity tag,
 * an infinite Luck effect for its sparkle and, for a creeper, its explosion radius. Switching the feature off later
 * leaves elites as they are.
 */
public final class EliteMobs {
    public static final String ELITE_TAG = "vanilla_plus_features.elite";
    static final Identifier HEALTH = Identifier.fromNamespaceAndPath("vanilla_plus_features", "elite_health");
    static final Identifier DAMAGE = Identifier.fromNamespaceAndPath("vanilla_plus_features", "elite_damage");
    static final Identifier SIZE = Identifier.fromNamespaceAndPath("vanilla_plus_features", "elite_size");
    /** A creeper's explosion radius when nothing changed it, as vanilla saves it. */
    static final int VANILLA_CREEPER_RADIUS = 3;

    private EliteMobs() {
    }

    public static boolean isElite(LivingEntity entity) {
        return entity.entityTags().contains(ELITE_TAG);
    }

    /** Whether the settings' list of elite mobs names this mob's type, with or without the {@code minecraft:} prefix. */
    static boolean listed(Mob mob, String types) {
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        for (String entry : types.split(",")) {
            String type = entry.trim();
            if (type.equals(id.toString()) || id.getNamespace().equals("minecraft") && type.equals(id.getPath())) {
                return true;
            }
        }
        return false;
    }

    static void promote(Mob mob, ServerLevelAccessor level, MobScaling.Factor factor, ServerConfig config) {
        mob.addTag(ELITE_TAG);
        double health = factor.multiplier(config.eliteHealthMultiplier);
        double damage = factor.multiplier(config.eliteDamageMultiplier);
        multiply(mob, Attributes.MAX_HEALTH, HEALTH, health);
        mob.setHealth(mob.getMaxHealth());
        if (mob instanceof Creeper creeper) {
            // A creeper's damage is its explosion; a bigger blast follows the damage multiplier by its square root.
            CreeperExplosionAccessor explosion = (CreeperExplosionAccessor) creeper;
            explosion.vanillaPlus$setExplosionRadius((int) Math.round(explosion.vanillaPlus$explosionRadius() * Math.sqrt(damage)));
        } else {
            multiply(mob, Attributes.ATTACK_DAMAGE, DAMAGE, damage);
        }
        if (config.eliteSize > 1 && hasRoomToGrow(mob, level, config.eliteSize)) {
            AttributeInstance scale = mob.getAttribute(Attributes.SCALE);
            if (scale != null) {
                scale.addOrReplacePermanentModifier(new AttributeModifier(SIZE, config.eliteSize - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
        }
        if (config.eliteParticles) {
            // Luck does nothing for a mob; its faint, ambient swirl marks the elite for every player, no pack needed.
            mob.addEffect(new MobEffectInstance(MobEffects.LUCK, MobEffectInstance.INFINITE_DURATION, 0, true, true, false));
        }
    }

    /** Adds a permanent multiplier to an attribute the mob has; {@code factor} 1 adds nothing. */
    static void multiply(Mob mob, Holder<Attribute> attribute, Identifier id, double factor) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null && factor > 1) {
            instance.addOrReplacePermanentModifier(new AttributeModifier(id, factor - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /** A larger elite must not end up inside blocks, so it only grows where its bigger box is free. */
    private static boolean hasRoomToGrow(Mob mob, ServerLevelAccessor level, double scale) {
        AABB box = mob.getBoundingBox();
        double halfWidth = box.getXsize() * scale / 2;
        double centreX = (box.minX + box.maxX) / 2;
        double centreZ = (box.minZ + box.maxZ) / 2;
        AABB grown = new AABB(centreX - halfWidth, box.minY, centreZ - halfWidth,
                centreX + halfWidth, box.minY + box.getYsize() * scale, centreZ + halfWidth);
        return level.noCollision(mob, grown);
    }

    /** The experience an entity drops, raised for elites while the feature is on. */
    public static int experience(LivingEntity entity, int experience) {
        ServerConfig config = ServerConfig.get();
        if (experience <= 0 || !config.eliteMobs || !isElite(entity)) {
            return experience;
        }
        return (int) Math.round(experience * config.eliteExperienceMultiplier);
    }
}
