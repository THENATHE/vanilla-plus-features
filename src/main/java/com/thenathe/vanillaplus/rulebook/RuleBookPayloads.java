package com.thenathe.vanillaplus.rulebook;

import com.thenathe.vanillaplus.VanillaPlusFeatures;
import com.thenathe.vanillaplus.network.ServerNetworking;
import io.netty.buffer.ByteBuf;
import java.util.function.IntFunction;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ByIdMap;

/** The buttons on the settings screen's "Rule book" page. Each does what a {@code /vpf rules} command does. */
public final class RuleBookPayloads {
    public enum Button {
        /** The page was opened; only asks for the status. */
        STATUS,
        USE_HELD_BOOK,
        PREVIEW,
        ASK_AGAIN,
        WELCOME_ITEMS;

        private static final IntFunction<Button> BY_ID = ByIdMap.continuous(Button::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
        static final StreamCodec<ByteBuf, Button> CODEC = ByteBufCodecs.idMapper(BY_ID, Button::ordinal);
    }

    /** C2S: an operator pressed a button. The server checks the permission. */
    public record Press(Button button) implements CustomPacketPayload {
        public static final Type<Press> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(VanillaPlusFeatures.MOD_ID, "rule_book_button"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Press> CODEC = StreamCodec.composite(
                Button.CODEC, Press::button,
                Press::new);

        @Override
        public Type<Press> type() {
            return TYPE;
        }
    }

    /** S2C: the stored book in a few words, and what came of the button, which is empty for {@link Button#STATUS}. */
    public record Status(Component book, Component reply) implements CustomPacketPayload {
        public static final Type<Status> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(VanillaPlusFeatures.MOD_ID, "rule_book_status"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Status> CODEC = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC, Status::book,
                ComponentSerialization.STREAM_CODEC, Status::reply,
                Status::new);

        @Override
        public Type<Status> type() {
            return TYPE;
        }
    }

    private RuleBookPayloads() {
    }

    static void initialize() {
        PayloadTypeRegistry.clientboundPlay().register(Status.TYPE, Status.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Press.TYPE, Press.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Press.TYPE, (payload, context) -> pressed(context.player(), payload.button()));
    }

    private static void pressed(ServerPlayer player, Button button) {
        if (!ServerNetworking.mayEditSettings(player)) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        Component reply = switch (button) {
            case STATUS -> Component.empty();
            case USE_HELD_BOOK -> RuleBook.useHeldBook(player).message();
            case PREVIEW -> RuleBook.preview(player).message();
            case ASK_AGAIN -> RuleBook.askEveryoneAgain(server).message();
            case WELCOME_ITEMS -> {
                WelcomeItemsMenu.open(player);
                yield Component.empty();
            }
        };
        ServerPlayNetworking.send(player, new Status(RuleBook.status(server), reply));
    }
}
