package com.thenathe.vanillaplus.villagerinventory;

import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.portable.RateLimiter;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Crouch and use a villager (or wandering trader) with the opener item to see and edit what it carries, in
 * vanilla's one-row chest screen so players without the mod can use it. Clients with the mod draw the same menu
 * with the villager beside its items.
 */
public final class VillagerInventories {
    private static final int OPEN_REQUESTS_PER_SECOND = 5;
    /** The same reach vanilla's trading screen allows. */
    static final double REACH_BUFFER = 4.0;
    private static final Identifier AIR = Identifier.withDefaultNamespace("air");

    private static final RateLimiter OPEN_LIMIT = new RateLimiter(OPEN_REQUESTS_PER_SECOND, Util::getMillis);

    private VillagerInventories() {
    }

    public static void initialize() {
        PayloadTypeRegistry.clientboundPlay().register(VillagerScreenPayload.TYPE, VillagerScreenPayload.CODEC);
        UseEntityCallback.EVENT.register(VillagerInventories::use);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> OPEN_LIMIT.forget(handler.player.getUUID()));
    }

    private static InteractionResult use(Player player, Level level, InteractionHand hand, Entity entity, EntityHitResult hit) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(entity instanceof AbstractVillager villager)
                || hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        ServerConfig config = ServerConfig.get();
        if (!config.villagerInventories || !isOpener(player.getMainHandItem(), config.villagerInventoryOpeners)
                || !coversKind(villager, config)) {
            return InteractionResult.PASS;
        }
        if (!mayUse(serverPlayer, config)) {
            serverPlayer.sendOverlayMessage(Component.translatableWithFallback("vanilla_plus_features.villager_inventory.operators_only",
                    "Only operators can look into villagers' inventories here."));
            return InteractionResult.SUCCESS_SERVER;
        }
        if (serverPlayer.containerMenu instanceof VillagerInventoryMenu open && open.villager() == villager) {
            return InteractionResult.SUCCESS_SERVER;
        }
        if (!OPEN_LIMIT.tryAcquire(serverPlayer.getUUID())) {
            return InteractionResult.SUCCESS_SERVER;
        }
        open(serverPlayer, villager);
        return InteractionResult.SUCCESS_SERVER;
    }

    static void open(ServerPlayer player, AbstractVillager villager) {
        player.openMenu(new SimpleMenuProvider((containerId, inventory, opener) -> {
            // The provider can be asked again later (to come back after a box opened from this screen closes),
            // so every menu checks the villager afresh.
            if (!(opener instanceof ServerPlayer viewer) || !stillValid(viewer, villager)) {
                return null;
            }
            if (ServerPlayNetworking.canSend(viewer, VillagerScreenPayload.TYPE)) {
                // Sent before the screen opens, so the client knows which screen to draw for this menu.
                ServerPlayNetworking.send(viewer, new VillagerScreenPayload(containerId, villager.getId()));
            }
            return new VillagerInventoryMenu(containerId, inventory, villager);
        }, title(villager)));
    }

    /** Whether {@code player} may still look at this villager's inventory: checked on every click and every tick. */
    static boolean stillValid(ServerPlayer player, AbstractVillager villager) {
        ServerConfig config = ServerConfig.get();
        return config.villagerInventories && coversKind(villager, config) && villager.isAlive() && !villager.isRemoved()
                && villager.level() == player.level() && player.isAlive() && !player.isSpectator()
                && player.isWithinEntityInteractionRange(villager, REACH_BUFFER) && mayUse(player, config);
    }

    private static boolean coversKind(AbstractVillager villager, ServerConfig config) {
        return villager instanceof Villager || config.villagerInventoryWanderingTraders;
    }

    private static boolean mayUse(ServerPlayer player, ServerConfig config) {
        return !config.villagerInventoryOperatorsOnly || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
                || player.level().getServer().isSingleplayerOwner(player.nameAndId());
    }

    /**
     * Whether {@code held} opens inventories. The setting lists item IDs, separated by commas ("stick" is read as
     * "minecraft:stick"); with none listed, an empty hand opens them. An ID that names no item opens nothing, so a
     * typo never turns every crouching right-click into opening.
     */
    static boolean isOpener(ItemStack held, String openers) {
        return opens(openers, held.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(held.getItem()));
    }

    /** The rule above, for the ID of the held item, or null for an empty hand. */
    static boolean opens(String openers, Identifier heldItem) {
        boolean anyListed = false;
        for (String entry : (openers == null ? "" : openers).split(",")) {
            String trimmed = entry.trim();
            Identifier id = Identifier.tryParse(trimmed);
            if (trimmed.isEmpty() || AIR.equals(id)) {
                continue;
            }
            anyListed = true;
            if (id != null && id.equals(heldItem)) {
                return true;
            }
        }
        return !anyListed && heldItem == null;
    }

    /** The custom name if it has one, otherwise the profession and its level: "Librarian (Expert)". */
    static Component title(AbstractVillager villager) {
        if (villager.hasCustomName() || !(villager instanceof Villager professional)) {
            return villager.getDisplayName();
        }
        VillagerData data = professional.getVillagerData();
        Component profession = data.profession().value().name();
        if (data.profession().is(VillagerProfession.NONE) || data.profession().is(VillagerProfession.NITWIT)) {
            return profession;
        }
        return Component.empty().append(profession).append(" (")
                .append(Component.translatable("merchant.level." + data.level())).append(")");
    }
}
