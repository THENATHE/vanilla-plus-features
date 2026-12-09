package com.thenathe.vanillaplus.petcare;

import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Healthier pets: every tamed animal gets more maximum health, as a share of its own, and heals a little at a time
 * while nothing has hurt it for a few seconds. One share applies to every kind of pet, and each kind can have its own
 * in the overrides list ({@code wolf=100}, for example).
 *
 * <p>The extra health is a vanilla attribute modifier on the pet, kept in step with the settings once a second.
 * Switching the feature off removes it from loaded pets; a world opened without the mod keeps it, harmlessly.
 */
public final class HealthierPets {
    static final Identifier HEALTH = Identifier.fromNamespaceAndPath("vanilla_plus_features", "healthier_pet");
    static final int CHECK_INTERVAL_TICKS = 20;
    /** A pet heals only after this long without being hurt. */
    static final int OUT_OF_COMBAT_TICKS = 100;

    /** Loaded animals that are or could become pets. Weak, so nothing is held on to after it leaves. */
    private static final Set<LivingEntity> LOADED = Collections.newSetFromMap(new WeakHashMap<>());

    private HealthierPets() {
    }

    public static void initialize() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (TamedPets.canBePet(entity) && entity instanceof LivingEntity living) {
                LOADED.add(living);
                update(living, ServerConfig.get());
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof LivingEntity living) {
                LOADED.remove(living);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(HealthierPets::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LOADED.clear());
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % CHECK_INTERVAL_TICKS != 0 || LOADED.isEmpty()) {
            return;
        }
        ServerConfig config = ServerConfig.get();
        boolean healNow = config.healthierPets && config.petHealAmount > 0
                && server.getTickCount() / CHECK_INTERVAL_TICKS % config.petHealSeconds == 0;
        for (LivingEntity pet : List.copyOf(LOADED)) {
            if (!pet.isAlive()) {
                continue;
            }
            update(pet, config);
            if (healNow && TamedPets.isPet(pet) && pet.getHealth() < pet.getMaxHealth()
                    && pet.getLastDamageSource(OUT_OF_COMBAT_TICKS) == null) {
                pet.heal((float) config.petHealAmount);
            }
        }
    }

    /** Puts the pet's extra health in step with the settings: added, changed or taken away. */
    private static void update(LivingEntity animal, ServerConfig config) {
        AttributeInstance maxHealth = animal.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) {
            return;
        }
        double wanted = config.healthierPets && TamedPets.isPet(animal) ? bonusFor(animal, config) : 0;
        AttributeModifier current = maxHealth.getModifier(HEALTH);
        if (current != null && current.amount() == wanted) {
            return;
        }
        if (wanted <= 0) {
            if (current != null) {
                maxHealth.removeModifier(HEALTH);
            }
            return;
        }
        maxHealth.addOrReplacePermanentModifier(new AttributeModifier(HEALTH, wanted, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    private static double bonusFor(Entity animal, ServerConfig config) {
        Identifier type = BuiltInRegistries.ENTITY_TYPE.getKey(animal.getType());
        Double override = override(config.petHealthOverrides, type);
        return override != null ? override : config.petHealthBonus;
    }

    /**
     * The share from an override entry such as {@code wolf=100} or {@code minecraft:parrot=250} (percent), or null when
     * no entry names this type. Entries that don't read as a type and a number are ignored.
     */
    static Double override(String overrides, Identifier type) {
        for (String entry : overrides.split(",")) {
            int equals = entry.indexOf('=');
            if (equals < 0) {
                continue;
            }
            String name = entry.substring(0, equals).trim();
            boolean matches = name.equals(type.toString()) || type.getNamespace().equals("minecraft") && name.equals(type.getPath());
            if (!matches) {
                continue;
            }
            try {
                double percent = Double.parseDouble(entry.substring(equals + 1).trim());
                return Double.isFinite(percent) ? Math.clamp(percent, 0, 1000) / 100 : null;
            } catch (NumberFormatException notANumber) {
                return null;
            }
        }
        return null;
    }
}
