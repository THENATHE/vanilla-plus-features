package com.thenathe.vanillaplus.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * S2C, this mod's own client only: the player closed a box they opened from their inventory screen, so the
 * client opens the inventory again. The server can't open a player's inventory screen itself.
 *
 * <p>The server also uses "can this client receive it" to tell whether the mod is installed on the client.
 */
public record ReturnToInventoryPayload() implements CustomPacketPayload {
    public static final ReturnToInventoryPayload INSTANCE = new ReturnToInventoryPayload();
    public static final Type<ReturnToInventoryPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(WheelPayloads.NAMESPACE, "return_to_inventory"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ReturnToInventoryPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<ReturnToInventoryPayload> type() {
        return TYPE;
    }
}
