package com.thenathe.vanillaplus.mobs;

import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.mixin.ArrowDamageAccessor;
import java.util.IdentityHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * Harder mobs: four features that make freshly spawned hostile mobs tougher, each with its own switch. All the work
 * happens once, as a mob joins the level, and is written on the mob as vanilla data; only a pack leader's aura runs
 * afterwards. Mobs already in the world, and mobs from sources the settings leave out, are never touched.
 */
public final class HarderMobs {
    /** Plain health and damage from the difficulty factor. */
    static final Identifier SCALED_HEALTH = Identifier.fromNamespaceAndPath("vanilla_plus_features", "scaled_health");
    static final Identifier SCALED_DAMAGE = Identifier.fromNamespaceAndPath("vanilla_plus_features", "scaled_damage");

    /** Leaders waiting to join the level, with the followers they should bring. */
    private static final Map<Mob, Followers> PENDING_PACKS = new IdentityHashMap<>();

    private record Followers(int count, MobScaling.Factor factor) {
    }

    private HarderMobs() {
    }

    public static void initialize() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> MobPacks.track(entity));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> MobPacks.untrack(entity));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> MobPacks.leaderDied(entity));
        ServerTickEvents.END_SERVER_TICK.register(MobPacks::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            MobPacks.serverStopped();
            PENDING_PACKS.clear();
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> MobDifficultyCommand.register(dispatcher));
    }

    private static boolean anyFeatureOn(ServerConfig config) {
        return config.mobGear || config.eliteMobs || config.mobPacks || config.mobScaling && config.mobScalingStats;
    }

    /** A mob spawned by vanilla's spawning is about to join a level. */
    public static void beforeAdding(Mob mob, ServerLevel level) {
        EntitySpawnReason reason = ((FreshSpawn) mob).vanillaPlus$takeSpawnReason();
        ServerConfig config = ServerConfig.get();
        if (reason == null || !(mob instanceof Enemy) || !anyFeatureOn(config)) {
            return;
        }
        SpawnSource source = SpawnSource.of(reason);
        if (source == SpawnSource.NATURAL && SpawnSource.structureOwnsSpawn(level, mob.blockPosition(), mob.getType().getCategory())) {
            source = SpawnSource.STRUCTURE;
        }
        if (source == null || !source.allowed(config)) {
            return;
        }
        MobScaling.Factor factor = MobScaling.at(level, mob.blockPosition());
        // Packs come only from natural spawning, where vanilla's mob caps can be checked for every follower.
        boolean leader = source == SpawnSource.NATURAL && config.mobPacks && EliteMobs.listed(mob, config.eliteTypes)
                && mob.getRandom().nextDouble() < factor.chance(config.mobPackChance);
        harden(mob, level, factor, config, leader);
        if (leader) {
            MobPacks.markLeader(mob);
            PENDING_PACKS.put(mob, new Followers(1 + mob.getRandom().nextInt(config.mobPackSize), factor));
        }
    }

    /** A mob has joined the level, or failed to; a leader that joined brings its followers now. */
    public static void afterAdding(Mob mob, ServerLevel level, boolean added) {
        Followers followers = PENDING_PACKS.remove(mob);
        if (followers != null && added) {
            MobPacks.spawnFollowers(mob, level, followers.count(), followers.factor());
        }
    }

    /**
     * A mob placed during world generation is about to be saved into its new chunk. Packs never form here.
     * The level is only asked for its spawn point, time and difficulty, which are safe to read off-thread.
     */
    @SuppressWarnings("deprecation")
    public static void beforeGenerating(Mob mob, WorldGenRegion region) {
        EntitySpawnReason reason = ((FreshSpawn) mob).vanillaPlus$takeSpawnReason();
        ServerConfig config = ServerConfig.get();
        if (reason == null || !(mob instanceof Enemy) || !anyFeatureOn(config)) {
            return;
        }
        SpawnSource source = SpawnSource.of(reason);
        if (source == null || !source.allowed(config)) {
            return;
        }
        harden(mob, region, MobScaling.at(region.getLevel(), mob.blockPosition()), config, false);
    }

    /** Applies every switched-on feature to one mob; a leader is always made an elite. */
    static void harden(Mob mob, ServerLevelAccessor level, MobScaling.Factor factor, ServerConfig config, boolean leader) {
        if (config.mobScaling && config.mobScalingStats && factor.total() > 1) {
            EliteMobs.multiply(mob, Attributes.MAX_HEALTH, SCALED_HEALTH, factor.total());
            EliteMobs.multiply(mob, Attributes.ATTACK_DAMAGE, SCALED_DAMAGE, factor.total());
            mob.setHealth(mob.getMaxHealth());
        }
        if (config.mobGear && MobGear.canWear(mob)) {
            MobGear.equip(mob, level, factor, config);
        }
        boolean elite = leader || config.eliteMobs && EliteMobs.listed(mob, config.eliteTypes)
                && mob.getRandom().nextDouble() < factor.chance(config.eliteChance);
        if (elite) {
            EliteMobs.promote(mob, level, factor, config);
        }
    }

    /**
     * Arrows don't use a skeleton's attack damage, so its damage bonuses from this mod are applied to them. They are
     * read from the skeleton's own attribute modifiers, so a skeleton keeps them with the features switched off.
     */
    public static void strengthenArrow(AbstractSkeleton skeleton, AbstractArrow arrow) {
        AttributeInstance damage = skeleton.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage == null) {
            return;
        }
        double multiplier = 1;
        for (Identifier id : new Identifier[] {EliteMobs.DAMAGE, SCALED_DAMAGE}) {
            AttributeModifier modifier = damage.getModifier(id);
            if (modifier != null && modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) {
                multiplier *= 1 + modifier.amount();
            }
        }
        if (multiplier > 1) {
            arrow.setBaseDamage(((ArrowDamageAccessor) arrow).vanillaPlus$baseDamage() * multiplier);
        }
    }
}
