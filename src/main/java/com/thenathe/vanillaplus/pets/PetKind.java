package com.thenathe.vanillaplus.pets;

import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;

/** The adapters deliberately share storage, binding and relocation behavior. */
public enum PetKind {
    PARROT, NAUTILUS, HORSE, HAPPY_GHAST, DOG, CAT;

    public static PetKind of(Entity entity) {
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
        return switch (type) {
            case "parrot" -> PARROT;
            case "nautilus", "zombie_nautilus" -> NAUTILUS;
            case "horse", "donkey", "mule", "llama", "trader_llama", "skeleton_horse",
                 "zombie_horse", "camel", "camel_husk" -> HORSE;
            case "happy_ghast" -> HAPPY_GHAST;
            case "wolf" -> DOG;
            case "cat" -> CAT;
            default -> null;
        };
    }

    public boolean enabled() {
        return switch (this) {
            case PARROT -> ServerConfig.get().callParrot;
            case NAUTILUS -> ServerConfig.get().callNautilus;
            case HORSE -> ServerConfig.get().callHorse;
            case HAPPY_GHAST -> ServerConfig.get().callHappyGhast;
            case DOG -> ServerConfig.get().callDog;
            case CAT -> ServerConfig.get().callCat;
        };
    }

    public boolean flies() {
        return this == PARROT || this == HAPPY_GHAST;
    }

    public boolean allows(Entity entity) {
        if (!enabled()) return false;
        if (this != HORSE && this != NAUTILUS) return true;
        String allowed = this == HORSE ? ServerConfig.get().callHorseTypes
            : ServerConfig.get().callNautilusTypes;
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
        for (String entry : allowed.split(",")) {
            if (entry.trim().replace("minecraft:", "").equals(type)) return true;
        }
        return false;
    }
}
