package com.thenathe.vanillaplus.network;

import com.thenathe.vanillaplus.portable.ContainerPath;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * The payloads of the open protocol used by Hotkey Wheel, exactly as written in {@code docs/PROTOCOL.md}.
 * Changing a field here changes the protocol, so bump {@link #PROTOCOL_VERSION} and the document with it.
 */
public final class WheelPayloads {
    public static final String NAMESPACE = "vanilla_plus_features";
    public static final int PROTOCOL_VERSION = 1;
    public static final int MAX_LIST_ENTRIES = 128;
    public static final int FLAG_OPEN_SHULKER = 1;
    public static final int FLAG_OPEN_ENDER_CHEST = 1 << 1;
    public static final int FLAG_NESTED_OPEN = 1 << 2;
    /** Larger than any valid path, so a malformed count is rejected instead of read for ever. */
    private static final int MAX_DECODED_STEPS = 16;

    private WheelPayloads() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(String path) {
        return new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(NAMESPACE, path));
    }

    static void writePath(RegistryFriendlyByteBuf buffer, ContainerPath path) {
        buffer.writeVarInt(path.depth());
        for (ContainerPath.Step step : path.steps()) {
            buffer.writeByte(step.container());
            buffer.writeVarInt(step.index());
        }
    }

    static ContainerPath readPath(RegistryFriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_DECODED_STEPS) {
            throw new DecoderException("Path with " + count + " steps");
        }
        List<ContainerPath.Step> steps = new ArrayList<>(count);
        for (int step = 0; step < count; step++) {
            steps.add(new ContainerPath.Step(buffer.readUnsignedByte(), buffer.readVarInt()));
        }
        // Shape rules (1 to 4 steps, which container may come where) are checked by the handler, which answers
        // with status 4 instead of dropping the connection.
        return new ContainerPath(steps);
    }

    /** S2C: the server speaks the protocol, and which parts of it are switched on. */
    public record Hello(int protocolVersion, int flags) implements CustomPacketPayload {
        public static final Type<Hello> TYPE = payloadType("hello");
        public static final StreamCodec<RegistryFriendlyByteBuf, Hello> CODEC = StreamCodec.of(
                (buffer, hello) -> {
                    buffer.writeVarInt(hello.protocolVersion());
                    buffer.writeByte(hello.flags());
                },
                buffer -> new Hello(buffer.readVarInt(), buffer.readUnsignedByte()));

        @Override
        public Type<Hello> type() {
            return TYPE;
        }
    }

    /** C2S: asks for every box and ender chest the player can open. */
    public record ListRequest(int requestId) implements CustomPacketPayload {
        public static final Type<ListRequest> TYPE = payloadType("list_request");
        public static final StreamCodec<RegistryFriendlyByteBuf, ListRequest> CODEC = StreamCodec.of(
                (buffer, request) -> buffer.writeVarInt(request.requestId()),
                buffer -> new ListRequest(buffer.readVarInt()));

        @Override
        public Type<ListRequest> type() {
            return TYPE;
        }
    }

    /** One openable item in a {@link ListReply}. */
    public record Entry(int kind, ContainerPath path, ItemStack display, long fingerprint) {
    }

    /** S2C: the answer to a {@link ListRequest}. */
    public record ListReply(int requestId, List<Entry> entries) implements CustomPacketPayload {
        public static final Type<ListReply> TYPE = payloadType("list");
        public static final StreamCodec<RegistryFriendlyByteBuf, ListReply> CODEC = StreamCodec.of(
                (buffer, reply) -> {
                    buffer.writeVarInt(reply.requestId());
                    buffer.writeVarInt(reply.entries().size());
                    for (Entry entry : reply.entries()) {
                        buffer.writeByte(entry.kind());
                        writePath(buffer, entry.path());
                        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, entry.display());
                        buffer.writeLong(entry.fingerprint());
                    }
                },
                buffer -> {
                    int requestId = buffer.readVarInt();
                    int count = buffer.readVarInt();
                    if (count < 0 || count > MAX_LIST_ENTRIES) {
                        throw new DecoderException("List with " + count + " entries");
                    }
                    List<Entry> entries = new ArrayList<>(count);
                    for (int index = 0; index < count; index++) {
                        int kind = buffer.readUnsignedByte();
                        ContainerPath path = readPath(buffer);
                        ItemStack display = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
                        entries.add(new Entry(kind, path, display, buffer.readLong()));
                    }
                    return new ListReply(requestId, entries);
                });

        public ListReply {
            entries = List.copyOf(entries);
        }

        @Override
        public Type<ListReply> type() {
            return TYPE;
        }
    }

    /** C2S: open the item at {@code path}, if it is still the one the list described. */
    public record Open(int kind, ContainerPath path, long fingerprint) implements CustomPacketPayload {
        public static final Type<Open> TYPE = payloadType("open");
        public static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.of(
                (buffer, open) -> {
                    buffer.writeByte(open.kind());
                    writePath(buffer, open.path());
                    buffer.writeLong(open.fingerprint());
                },
                buffer -> new Open(buffer.readUnsignedByte(), readPath(buffer), buffer.readLong()));

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    /** S2C: how an {@link Open} went. */
    public record OpenResult(int status, Component message) implements CustomPacketPayload {
        public static final Type<OpenResult> TYPE = payloadType("open_result");
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenResult> CODEC = StreamCodec.of(
                (buffer, result) -> {
                    buffer.writeByte(result.status());
                    ComponentSerialization.STREAM_CODEC.encode(buffer, result.message());
                },
                buffer -> new OpenResult(buffer.readUnsignedByte(), ComponentSerialization.STREAM_CODEC.decode(buffer)));

        @Override
        public Type<OpenResult> type() {
            return TYPE;
        }
    }
}
