package com.thenathe.vanillaplus.features;

import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.pets.PetFeatures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * Unbreakable Leads: a leashed animal that gets too far from whoever holds the lead is brought to a safe spot
 * beside them instead of the lead snapping, and boosting with a firework while gliding no longer cuts leads.
 * The idea comes from Kim-Lan's Strong Leads; this is an independent implementation.
 *
 * <p>Everything else that ends a leash is left to vanilla: the holder dying or changing dimension, shears, a
 * player unleashing by hand, the animal dying or mounting something. No lead item is ever made or taken here.
 */
public final class UnbreakableLeads {
    private static final int SEARCH_RADIUS = 4;

    private UnbreakableLeads() {
    }

    public static boolean keepsLeashesOnBoost() {
        ServerConfig config = ServerConfig.get();
        return config.unbreakableLeads && config.leadsKeepOnFirework;
    }

    /**
     * Runs before vanilla's leash tick. Returns false to skip vanilla's check this tick, which only happens while
     * the animal is past snapping distance and there is nowhere safe to put it: the lead holds and the next tick
     * tries again.
     */
    public static boolean beforeLeashTick(ServerLevel level, Entity entity) {
        ServerConfig config = ServerConfig.get();
        if (!config.unbreakableLeads || !config.leadsBringToHolder || !(entity instanceof Leashable leashable)
                || !leashable.isLeashed()) {
            return true;
        }
        Entity holder = leashable.getLeashHolder();
        if (holder == null || holder.level() != level || !entity.canInteractWithLevel() || !holder.canInteractWithLevel()) {
            return true;
        }
        if (leashable.leashDistanceTo(holder) <= leashable.leashSnapDistance()) {
            // A lead that never snaps can pull an animal off a ledge after its holder. While the animal is in the air
            // with its holder too, or hangs above them, the lead carries it, as under a happy ghast, so it lands
            // without fall damage.
            if (!entity.onGround() && (!holder.onGround() || entity.getY() > holder.getY())) {
                entity.resetFallDistance();
            }
            return true;
        }
        // A player riding the animal or boat steers it; moving them would be a surprise, so vanilla decides.
        if (entity.isPassenger() || entity.hasPassenger(passenger -> passenger instanceof Player)) {
            return true;
        }
        Vec3 spot = safeSpotNear(level, entity, holder, leashable.leashSnapDistance() - 1);
        if (spot == null) {
            return false;
        }
        entity.teleport(new TeleportTransition(level, spot, Vec3.ZERO, entity.getYRot(), entity.getXRot(),
                TeleportTransition.DO_NOTHING));
        entity.resetFallDistance();
        if (entity instanceof Mob mob) {
            mob.getNavigation().stop();
        }
        // Every spot is within reach of the holder; if one somehow weren't, skipping vanilla's check keeps the lead.
        return leashable.leashDistanceTo(holder) <= leashable.leashSnapDistance();
    }

    /**
     * Where to put the animal: the nearest spot around the holder where it and its passengers fit, out of lava and
     * fire, standing on something or swimming. Failing that:
     * <ul>
     * <li>beside a holder who glides or flies, or for an animal that flies, an open spot, as long as there is
     * ground below it, so nothing hangs over the void;</li>
     * <li>below a holder who is falling, the ground they are falling towards, once it is within reach, so the
     * animal waits up top until then instead of falling with them.</li>
     * </ul>
     * Null when there is nowhere yet.
     */
    static Vec3 safeSpotNear(ServerLevel level, Entity entity, Entity holder, double reach) {
        BlockPos center = holder.blockPosition();
        boolean flies = canFly(entity);
        boolean needsWater = entity instanceof WaterAnimal;
        Vec3 open = null;
        for (int radius = 1; radius <= SEARCH_RADIUS; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) != radius && Math.abs(dz) != radius) {
                        continue;
                    }
                    for (int dy = -3; dy <= 2; dy++) {
                        BlockPos pos = center.offset(dx, dy, dz);
                        Vec3 candidate = Vec3.atBottomCenterOf(pos);
                        if (!fits(level, entity, pos, candidate, needsWater)) {
                            continue;
                        }
                        if (standsOn(level, pos)) {
                            return candidate;
                        }
                        if (open == null && (flies || isAirborne(holder)) && groundBelow(level, pos)) {
                            open = candidate;
                        }
                    }
                }
            }
        }
        if (open != null) {
            return open;
        }
        return holder.onGround() ? null : groundBeneath(level, entity, holder, reach, needsWater);
    }

    private static boolean fits(ServerLevel level, Entity entity, BlockPos pos, Vec3 candidate, boolean needsWater) {
        return level.isInWorldBounds(pos) && (!needsWater || level.getFluidState(pos).is(FluidTags.WATER))
                && PetFeatures.safeGroupAt(level, entity, candidate);
    }

    /** A spot to stand on below a falling holder, close enough to them to keep the lead. */
    private static Vec3 groundBeneath(ServerLevel level, Entity entity, Entity holder, double reach, boolean needsWater) {
        BlockPos center = holder.blockPosition();
        Vec3 holderCenter = holder.getBoundingBox().getCenter();
        for (int depth = 4; depth <= reach; depth++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos pos = center.offset(dx, -depth, dz);
                    Vec3 candidate = Vec3.atBottomCenterOf(pos);
                    double distance = candidate.add(0, entity.getBbHeight() / 2, 0).distanceTo(holderCenter);
                    if (distance <= reach && fits(level, entity, pos, candidate, needsWater) && standsOn(level, pos)) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    /** A holder who glides, flies or is carried through the air, rather than one who is just falling. */
    private static boolean isAirborne(Entity holder) {
        if (holder instanceof Player player && (player.isFallFlying() || player.getAbilities().flying)) {
            return true;
        }
        Entity vehicle = holder.getRootVehicle();
        return holder.isNoGravity() || vehicle != holder && canFly(vehicle);
    }

    private static boolean canFly(Entity entity) {
        return entity.isNoGravity() || entity instanceof HappyGhast
                || entity instanceof Mob mob && mob.getNavigation() instanceof FlyingPathNavigation;
    }

    /** Standing on something solid, or in water or on its surface. */
    private static boolean standsOn(ServerLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                || level.getFluidState(pos).is(FluidTags.WATER) || level.getFluidState(below).is(FluidTags.WATER);
    }

    /** Whether falling from {@code pos} would land on something, or in water, rather than in lava or the void. */
    private static boolean groundBelow(ServerLevel level, BlockPos pos) {
        for (BlockPos below = pos.below(); below.getY() >= level.getMinY(); below = below.below()) {
            if (level.getFluidState(below).is(FluidTags.LAVA)) {
                return false;
            }
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()
                    || level.getFluidState(below).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }
}
