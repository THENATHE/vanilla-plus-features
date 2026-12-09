package com.thenathe.vanillaplus.petcare;

import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import org.jspecify.annotations.Nullable;

/**
 * Which animals count as pets for collars and healthier pets: every tamed animal with an owner. That is every
 * tamable animal (wolves, cats, parrots, nautiluses) once tamed, and every horse-like animal (horses, donkeys, mules,
 * llamas, camels and the rest) once tamed by a player.
 */
final class TamedPets {
    private TamedPets() {
    }

    /** Animals that can ever become pets, so their loading or dying is worth noticing. */
    static boolean canBePet(Entity entity) {
        return entity instanceof TamableAnimal || entity instanceof AbstractHorse;
    }

    static boolean isPet(Entity entity) {
        if (owner(entity) == null) {
            return false;
        }
        if (entity instanceof TamableAnimal animal) {
            return animal.isTame();
        }
        return entity instanceof AbstractHorse horse && horse.isTamed();
    }

    static @Nullable UUID owner(Entity entity) {
        if (entity instanceof OwnableEntity ownable && entity instanceof LivingEntity) {
            EntityReference<LivingEntity> owner = ownable.getOwnerReference();
            return owner == null ? null : owner.getUUID();
        }
        return null;
    }

    static boolean ownedBy(Entity entity, UUID player) {
        return player.equals(owner(entity));
    }
}
