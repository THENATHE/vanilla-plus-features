package com.thenathe.vanillaplus.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * C2S, this mod's own client only: sent just before an {@code open} request made from the inventory screen
 * (the creative inventory, where clicks never reach the server), so closing the box returns to that screen.
 */
public record ReturnHintPayload() implements CustomPacketPayload {
    public static final ReturnHintPayload INSTANCE = new ReturnHintPayload();
    public static final Type<ReturnHintPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(WheelPayloads.NAMESPACE, "return_hint"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ReturnHintPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<ReturnHintPayload> type() {
        return TYPE;
    }
}
