package com.thenathe.vanillaplus.villagerinventory;

import com.thenathe.vanillaplus.network.WheelPayloads;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * S2C, this mod's own client only: the one-row chest screen about to open with {@code containerId} shows the
 * inventory of the villager with entity ID {@code entityId}, so the client can draw it with the villager beside it.
 * The menu itself is vanilla's, and players without the mod never receive this.
 */
public record VillagerScreenPayload(int containerId, int entityId) implements CustomPacketPayload {
    public static final Type<VillagerScreenPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(WheelPayloads.NAMESPACE, "villager_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VillagerScreenPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, VillagerScreenPayload::containerId,
            ByteBufCodecs.VAR_INT, VillagerScreenPayload::entityId,
            VillagerScreenPayload::new);

    @Override
    public Type<VillagerScreenPayload> type() {
        return TYPE;
    }
}
