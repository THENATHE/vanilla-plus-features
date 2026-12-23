package com.thenathe.vanillaplus.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * S2C, never sent: "can this client receive it" tells the server that the client's anvil screen shows any price. Versions
 * of the mod before 1.3.3 say "Too Expensive!" from 40 levels on, as the game does.
 */
public record AnvilPricesPayload() implements CustomPacketPayload {
    public static final AnvilPricesPayload INSTANCE = new AnvilPricesPayload();
    public static final Type<AnvilPricesPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(WheelPayloads.NAMESPACE, "anvil_prices"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AnvilPricesPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<AnvilPricesPayload> type() {
        return TYPE;
    }
}
