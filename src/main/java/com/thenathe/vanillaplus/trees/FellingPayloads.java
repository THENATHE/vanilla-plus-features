package com.thenathe.vanillaplus.trees;

import com.thenathe.vanillaplus.VanillaPlusFeatures;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * A player's tree felling trigger, shown and changed in the settings screen of players who have the mod. Whether
 * felling is on and the server's default trigger travel with the server settings.
 */
public final class FellingPayloads {
    private static final int MAX_ID_LENGTH = 32;

    private FellingPayloads() {
    }

    /** S2C: this player's own trigger, or an empty string when they haven't chosen one. */
    public record Choice(String trigger) implements CustomPacketPayload {
        public static final Type<Choice> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(VanillaPlusFeatures.MOD_ID, "tree_felling_choice"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Choice> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(MAX_ID_LENGTH), Choice::trigger,
                Choice::new);

        @Override
        public Type<Choice> type() {
            return TYPE;
        }
    }

    /** C2S: the player picked a trigger. */
    public record Choose(String trigger) implements CustomPacketPayload {
        public static final Type<Choose> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(VanillaPlusFeatures.MOD_ID, "choose_tree_felling"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Choose> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(MAX_ID_LENGTH), Choose::trigger,
                Choose::new);

        @Override
        public Type<Choose> type() {
            return TYPE;
        }
    }
}
