package com.thenathe.vanillaplus.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * C2S, this mod's own client only: open the crafting station in this slot of the player's inventory. Sent for a
 * right-click in the creative inventory, where clicks never reach the server.
 */
public record OpenStationPayload(int inventoryIndex) implements CustomPacketPayload {
    public static final Type<OpenStationPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(WheelPayloads.NAMESPACE, "open_station"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenStationPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, OpenStationPayload::inventoryIndex, OpenStationPayload::new);

    @Override
    public Type<OpenStationPayload> type() {
        return TYPE;
    }
}
