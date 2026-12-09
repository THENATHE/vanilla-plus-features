package com.thenathe.vanillaplus.leaves;

import com.thenathe.vanillaplus.network.WheelPayloads;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** The two small payloads that switch riding through leaves on for one player. */
public final class LeavesPayloads {
    private LeavesPayloads() {
    }

    /** C2S: this client has the riding-through-leaves part, at the given protocol version. */
    public record Hello(int protocolVersion) implements CustomPacketPayload {
        public static final Type<Hello> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WheelPayloads.NAMESPACE, "ride_leaves_hello"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Hello> CODEC = StreamCodec.of(
                (buffer, hello) -> buffer.writeVarInt(hello.protocolVersion()),
                buffer -> new Hello(buffer.readVarInt()));

        @Override
        public Type<Hello> type() {
            return TYPE;
        }
    }

    /** S2C: whether this player's steered mounts pass through leaves right now. */
    public record State(boolean enabled) implements CustomPacketPayload {
        public static final Type<State> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WheelPayloads.NAMESPACE, "ride_leaves"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of(
                (buffer, state) -> buffer.writeBoolean(state.enabled()),
                buffer -> new State(buffer.readBoolean()));

        @Override
        public Type<State> type() {
            return TYPE;
        }
    }
}
