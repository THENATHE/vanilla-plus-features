package com.thenathe.vanillaplus.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.thenathe.vanillaplus.client.bars.CompactBars;
import com.thenathe.vanillaplus.client.bars.RidingBars;
import com.thenathe.vanillaplus.client.portable.KeptPointer;
import com.thenathe.vanillaplus.client.portable.OpenItemMarks;
import com.thenathe.vanillaplus.client.villagerinventory.VillagerInventoryClient;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.features.AnvilLimit;
import com.thenathe.vanillaplus.features.TemperTakeover;
import com.thenathe.vanillaplus.hoppers.HopperModules;
import com.thenathe.vanillaplus.leaves.LeavesPayloads;
import com.thenathe.vanillaplus.leaves.RideThroughLeaves;
import com.thenathe.vanillaplus.network.AnvilPricesPayload;
import com.thenathe.vanillaplus.network.OpenStationPayload;
import com.thenathe.vanillaplus.network.ReturnHintPayload;
import com.thenathe.vanillaplus.network.ReturnToInventoryPayload;
import com.thenathe.vanillaplus.network.SettingsPayloads;
import com.thenathe.vanillaplus.network.WheelPayloads;
import com.thenathe.vanillaplus.portable.ContainerPath;
import com.thenathe.vanillaplus.portable.PortableKind;
import com.thenathe.vanillaplus.trees.FellingPayloads;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class VanillaPlusClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("vanilla_plus_features", "main"));
    private static KeyMapping openSettings;

    @Override
    public void onInitializeClient() {
        registerReceivers();
        ChalkCreativeTab.register();
        SwiftFlightBooks.register();
        VillagerInventoryClient.initialize();
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> TreeFellingChoice.reset());

        // Hopper screens follow the module slot rules only when the server has the mod with modules on.
        HopperModules.setClientRules(() -> {
            ServerConfig settings = ClientState.serverSettings();
            return settings != null && settings.hopperModules;
        });
        CompactBars.register();
        RidingBars.register();
        OpenItemMarks.register();
        registerRideThroughLeaves();

        // Unbound by default, so it never takes a key another mod already uses.
        openSettings = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.vanilla_plus_features.settings",
                InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openSettings.consumeClick()) {
                client.gui.setScreen(VanillaPlusSettings.create(client.gui.screen()));
            }
        });

        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            PortableKind kind = PortableKind.of(stack);
            if (kind != null && ClientConfig.get().tooltipHint && ClientState.canOpen(kind)) {
                lines.add(Component.translatable("vanilla_plus_features.tooltip.open").withStyle(ChatFormatting.GRAY));
            }
        });

        // The mod's looks (armored elytra, gravestones, chalk, pet collars, hopper modules, Turtle Shell Boxes): on by default, and
        // listed with the other resource packs so it can be moved or switched off. It's also released as a separate pack for
        // players without the mod. The ID stays "armored_elytra", so players' pack order and choice carry over.
        FabricLoader.getInstance().getModContainer("vanilla_plus_features").ifPresent(container ->
                ResourceLoader.registerBuiltinPack(Identifier.fromNamespaceAndPath("vanilla_plus_features", "armored_elytra"),
                        "resourcepacks/vanilla_plus_features", container,
                        Component.translatable("vanilla_plus_features.pack.name"), PackActivationType.DEFAULT_ENABLED));
    }

    private static void registerReceivers() {
        AnvilLimit.setLiftedByServer(ClientState::anvilLimitLifted);
        ClientPlayNetworking.registerGlobalReceiver(AnvilPricesPayload.TYPE, (payload, context) -> { });
        ClientPlayNetworking.registerGlobalReceiver(WheelPayloads.Hello.TYPE, (payload, context) ->
                ClientState.hello(payload.protocolVersion(), payload.flags()));
        ClientPlayNetworking.registerGlobalReceiver(SettingsPayloads.Snapshot.TYPE, (payload, context) -> {
            ServerConfig settings = ServerConfig.fromJson(payload.json());
            Set<TemperTakeover.Feature> leftToTemper = settings == null ? Set.of() : TemperTakeover.leftToTemper(payload.json());
            boolean liftsAnvilLimit = settings != null && AnvilLimit.isLiftedBy(settings, payload.json(), leftToTemper);
            ClientState.settings(payload.canEdit(), settings, leftToTemper, liftsAnvilLimit);
        });
        ClientPlayNetworking.registerGlobalReceiver(ReturnToInventoryPayload.TYPE, (payload, context) -> {
            Minecraft client = context.client();
            if (ClientConfig.get().returnToInventory && client.player != null && client.gui.screen() == null) {
                KeptPointer.whileReturning(() -> client.gui.setScreen(new InventoryScreen(client.player)));
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(WheelPayloads.ListReply.TYPE, (payload, context) -> {
            ClientState.PendingOpen pending = ClientState.takePendingOpen(payload.requestId());
            if (pending == null) {
                return;
            }
            for (WheelPayloads.Entry entry : payload.entries()) {
                if (entry.kind() == pending.kind().id() && entry.path().equals(pending.path())) {
                    if (ClientConfig.get().returnToInventory) {
                        ClientPlayNetworking.send(ReturnHintPayload.INSTANCE);
                    }
                    ClientPlayNetworking.send(new WheelPayloads.Open(entry.kind(), entry.path(), entry.fingerprint()));
                    return;
                }
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(WheelPayloads.OpenResult.TYPE, (payload, context) -> {
            if (payload.status() != 0 && context.client().player != null) {
                context.client().player.sendOverlayMessage(payload.message());
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(FellingPayloads.Choice.TYPE, (payload, context) ->
                TreeFellingChoice.received(payload.trigger()));
        RuleBookPage.registerReceiver();
    }

    /**
     * Riding through leaves only switches on once the server answers this client's hello, so a server without the
     * feature (or an older copy of the mod) leaves the leaves solid.
     */
    private static void registerRideThroughLeaves() {
        ClientPlayNetworking.registerGlobalReceiver(LeavesPayloads.State.TYPE, (payload, context) ->
                RideThroughLeaves.setClientEnabled(payload.enabled()));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (ClientPlayNetworking.canSend(LeavesPayloads.Hello.TYPE)) {
                ClientPlayNetworking.send(new LeavesPayloads.Hello(RideThroughLeaves.PROTOCOL_VERSION));
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> RideThroughLeaves.setClientEnabled(false));
    }

    /** Opens a box, ender chest or station clicked in the creative inventory, where clicks never reach the server. */
    public static boolean openFromCreativeSlot(PortableKind kind, int inventoryIndex) {
        if (!ClientConfig.get().creativeOpening || !ClientState.canOpen(kind)
                || !ClientPlayNetworking.canSend(WheelPayloads.ListRequest.TYPE)) {
            return false;
        }
        if (kind == PortableKind.CRAFTING_STATION) {
            if (ClientConfig.get().returnToInventory) {
                ClientPlayNetworking.send(ReturnHintPayload.INSTANCE);
            }
            ClientPlayNetworking.send(new OpenStationPayload(inventoryIndex));
            return true;
        }
        ContainerPath path = ContainerPath.of(new ContainerPath.Step(ContainerPath.PLAYER_INVENTORY, inventoryIndex));
        int requestId = ClientState.startOpen(kind, path);
        ClientPlayNetworking.send(new WheelPayloads.ListRequest(requestId));
        return true;
    }
}
