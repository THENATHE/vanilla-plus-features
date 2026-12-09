package com.thenathe.vanillaplus.client.bars;

import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/** Vanilla's heart sprites by name, chosen the way the game chooses them. */
final class HeartSprites {
    enum Kind {
        NORMAL(""),
        POISONED("poisoned_"),
        WITHERED("withered_"),
        FROZEN("frozen_"),
        ABSORBING("absorbing_"),
        VEHICLE("vehicle_");

        private final String prefix;

        Kind(String prefix) {
            this.prefix = prefix;
        }

        /** Hearts that show an effect keep their look on every layer. */
        boolean showsEffect() {
            return this == POISONED || this == WITHERED || this == FROZEN;
        }
    }

    private HeartSprites() {
    }

    /** The player's hearts in the same order of precedence as vanilla: poison, then wither, then freezing. */
    static Kind kindFor(Player player) {
        if (player.hasEffect(MobEffects.POISON)) {
            return Kind.POISONED;
        }
        if (player.hasEffect(MobEffects.WITHER)) {
            return Kind.WITHERED;
        }
        if (player.isFullyFrozen()) {
            return Kind.FROZEN;
        }
        return Kind.NORMAL;
    }

    static Identifier container(boolean hardcore, boolean blink) {
        return heartSprite("container" + (hardcore ? "_hardcore" : "") + (blink ? "_blinking" : ""));
    }

    static Identifier vehicleContainer() {
        return heartSprite("vehicle_container");
    }

    /** A filled heart; mount hearts have no hardcore look. */
    static Identifier heart(Kind kind, boolean hardcore, boolean half) {
        String hardcorePart = hardcore && kind != Kind.VEHICLE ? "hardcore_" : "";
        return heartSprite(kind.prefix + hardcorePart + (half ? "half" : "full"));
    }

    private static Identifier heartSprite(String name) {
        return Identifier.withDefaultNamespace("hud/heart/" + name);
    }
}
