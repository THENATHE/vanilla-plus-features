package com.thenathe.vanillaplus.network;

import com.thenathe.vanillaplus.portable.OpenHints;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * S2C, this mod's own client only: which slots of the screen just opened hold the box or ender chest the screen
 * belongs to, so the client can grey it out. Sent right after the screen opens.
 */
public record OpenedItemPayload(int containerId, List<Integer> slots) implements CustomPacketPayload {
    /** Far more than a screen can have; a larger count is a malformed packet. */
    private static final int MAX_SLOTS = 64;

    public static final Type<OpenedItemPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(WheelPayloads.NAMESPACE, "opened_item"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenedItemPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.containerId());
                buffer.writeVarInt(payload.slots().size());
                payload.slots().forEach(buffer::writeVarInt);
            },
            buffer -> {
                int containerId = buffer.readVarInt();
                int count = buffer.readVarInt();
                if (count < 0 || count > MAX_SLOTS) {
                    throw new DecoderException("Too many opened item slots: " + count);
                }
                List<Integer> slots = new ArrayList<>(count);
                for (int index = 0; index < count; index++) {
                    slots.add(buffer.readVarInt());
                }
                return new OpenedItemPayload(containerId, slots);
            });

    public OpenedItemPayload {
        slots = List.copyOf(slots);
    }

    public static void send(ServerPlayer player, AbstractContainerMenu menu) {
        if (!ServerPlayNetworking.canSend(player, TYPE)) {
            return;
        }
        List<Integer> slots = new ArrayList<>();
        for (int index = 0; index < menu.slots.size() && slots.size() < MAX_SLOTS; index++) {
            if (OpenHints.isOpenItemSlot(menu, index)) {
                slots.add(index);
            }
        }
        ServerPlayNetworking.send(player, new OpenedItemPayload(menu.containerId, slots));
    }

    @Override
    public Type<OpenedItemPayload> type() {
        return TYPE;
    }
}
