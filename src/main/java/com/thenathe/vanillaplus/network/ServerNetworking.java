package com.thenathe.vanillaplus.network;

import com.thenathe.vanillaplus.config.FeatureSwitches;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.features.TemperTakeover;
import com.thenathe.vanillaplus.portable.PortableOpening;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

/** Registers every payload and answers the ones clients send. */
public final class ServerNetworking {
    private ServerNetworking() {
    }

    public static void initialize() {
        PayloadTypeRegistry.clientboundPlay().register(WheelPayloads.Hello.TYPE, WheelPayloads.Hello.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(WheelPayloads.ListReply.TYPE, WheelPayloads.ListReply.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(WheelPayloads.OpenResult.TYPE, WheelPayloads.OpenResult.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ReturnToInventoryPayload.TYPE, ReturnToInventoryPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SettingsPayloads.Snapshot.TYPE, SettingsPayloads.Snapshot.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(OpenedItemPayload.TYPE, OpenedItemPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(AnvilPricesPayload.TYPE, AnvilPricesPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(WheelPayloads.ListRequest.TYPE, WheelPayloads.ListRequest.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(WheelPayloads.Open.TYPE, WheelPayloads.Open.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ReturnHintPayload.TYPE, ReturnHintPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(OpenStationPayload.TYPE, OpenStationPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SettingsPayloads.Update.TYPE, SettingsPayloads.Update.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(WheelPayloads.ListRequest.TYPE, (payload, context) ->
                answerList(context.player(), payload.requestId()));
        ServerPlayNetworking.registerGlobalReceiver(WheelPayloads.Open.TYPE, (payload, context) -> {
            PortableOpening.Result result = PortableOpening.openRequest(context.player(), payload.kind(), payload.path(), payload.fingerprint());
            context.responseSender().sendPacket(new WheelPayloads.OpenResult(result.status(), result.message()));
        });
        ServerPlayNetworking.registerGlobalReceiver(ReturnHintPayload.TYPE, (payload, context) ->
                PortableOpening.markReturnHint(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(OpenStationPayload.TYPE, (payload, context) ->
                PortableOpening.openStationRequest(context.player(), payload.inventoryIndex()));
        ServerPlayNetworking.registerGlobalReceiver(SettingsPayloads.Update.TYPE, (payload, context) ->
                updateSettings(context.player(), payload.json()));

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            sendHello(handler.player);
            sendSettings(handler.player);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> PortableOpening.forget(handler.player));
    }

    public static int helloFlags() {
        ServerConfig config = ServerConfig.get();
        int flags = 0;
        if (config.openShulkerBoxes) {
            flags |= WheelPayloads.FLAG_OPEN_SHULKER;
        }
        if (config.openEnderChests) {
            flags |= WheelPayloads.FLAG_OPEN_ENDER_CHEST;
        }
        if (config.nestedOpening) {
            flags |= WheelPayloads.FLAG_NESTED_OPEN;
        }
        return flags;
    }

    public static void sendHello(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, WheelPayloads.Hello.TYPE)) {
            ServerPlayNetworking.send(player, new WheelPayloads.Hello(WheelPayloads.PROTOCOL_VERSION, helloFlags()));
        }
    }

    public static void sendSettings(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, SettingsPayloads.Snapshot.TYPE)) {
            ServerPlayNetworking.send(player, new SettingsPayloads.Snapshot(mayEditSettings(player),
                    TemperTakeover.markSettings(ServerConfig.get().toJson())));
        }
    }

    /** Operators (permission level 2 and up) and the host of a singleplayer world. */
    public static boolean mayEditSettings(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) || server.isSingleplayerOwner(player.nameAndId());
    }

    private static void answerList(ServerPlayer player, int requestId) {
        if (!PortableOpening.allowListRequest(player)) {
            return;
        }
        List<WheelPayloads.Entry> entries = PortableOpening.listOpenable(player, WheelPayloads.MAX_LIST_ENTRIES).stream()
                .map(item -> new WheelPayloads.Entry(item.kind().id(), item.path(), item.display(), item.fingerprint()))
                .toList();
        ServerPlayNetworking.send(player, new WheelPayloads.ListReply(requestId, entries));
    }

    private static void updateSettings(ServerPlayer player, String json) {
        if (!mayEditSettings(player)) {
            player.sendSystemMessage(Component.translatableWithFallback("vanilla_plus_features.settings.denied",
                    "Only operators can change the server settings."));
            sendSettings(player);
            return;
        }
        ServerConfig updated = ServerConfig.get().changedBy(json);
        if (updated == null) {
            player.sendSystemMessage(Component.translatableWithFallback("vanilla_plus_features.settings.unreadable",
                    "The server couldn't read those settings, so nothing changed."));
            sendSettings(player);
            return;
        }
        applySettings(player.level().getServer(), updated);
    }

    /** Makes {@code updated} the live settings and tells every player. */
    public static void applySettings(MinecraftServer server, ServerConfig updated) {
        int oldFlags = helloFlags();
        ServerConfig before = ServerConfig.get();
        ServerConfig.replace(updated);
        FeatureSwitches.settingsChanged(server, before, ServerConfig.get());
        boolean flagsChanged = oldFlags != helloFlags();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PortableOpening.closeDisabled(player);
            sendSettings(player);
            if (flagsChanged) {
                sendHello(player);
            }
        }
    }
}
