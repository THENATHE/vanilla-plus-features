package com.thenathe.vanillaplus.portable;

import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.features.TurtleShellBox;
import com.thenathe.vanillaplus.mixin.PlayerEnderChestContainerAccessor;
import com.thenathe.vanillaplus.network.OpenedItemPayload;
import com.thenathe.vanillaplus.network.ReturnToInventoryPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.LockCode;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.SeededContainerLoot;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Opens shulker boxes, ender chests and crafting stations from items, and keeps track of what each player has open.
 *
 * <p>Every way in ends in {@link #open}: right-clicking in the air, right-clicking the item in a slot, the
 * {@code /shulker} command, the wheel protocol's {@code open} request and a station clicked in the creative inventory.
 */
public final class PortableOpening {
    public static final int OPENED = 0;
    public static final int UNSUPPORTED = 1;
    public static final int STALE = 2;
    public static final int NOT_ALLOWED = 3;
    public static final int INVALID = 4;

    private static final int REQUESTS_PER_SECOND = 5;
    private static final RateLimiter OPEN_LIMIT = new RateLimiter(REQUESTS_PER_SECOND, System::currentTimeMillis);
    private static final RateLimiter LIST_LIMIT = new RateLimiter(REQUESTS_PER_SECOND, System::currentTimeMillis);

    private static final Map<UUID, PortableSession> ACTIVE = new HashMap<>();
    private static final Map<UUID, PendingOpen> PENDING = new HashMap<>();
    private static final Map<UUID, OpenedProvider> LAST_PROVIDER = new HashMap<>();
    private static final Map<UUID, Boolean> RETURN_HINT = new HashMap<>();

    /** The outcome of an open attempt, as sent back in {@code open_result}. */
    public record Result(int status, Component message) {
        boolean opened() {
            return status == OPENED;
        }
    }

    private record PendingOpen(PortableKind kind, ClickTarget target, boolean returnToInventory, int tick) {
    }

    /** Where a right-clicked item sits: a real slot, plus steps into an opened box for items inside it. */
    private record ClickTarget(PortableRoot root, List<ContainerPath.Step> nestedSteps, boolean needsCarriedEnderChest) {
        static ClickTarget direct(PortableRoot root) {
            return new ClickTarget(root, List.of(), false);
        }
    }

    private record OpenedProvider(int containerId, MenuProvider provider) {
    }

    private PortableOpening() {
    }

    // Triggers

    /** Right-click in the air with a box, ender chest or station in hand. Returns true when that did something. */
    public static boolean openFromHand(ServerPlayer player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        PortableKind kind = PortableKind.of(held);
        // A vanilla client sends a second use packet for the offhand when the main hand "did nothing" on its side;
        // once a screen is open, that one must not open a second box on top.
        if (kind == null || !kind.enabled() || player.containerMenu != player.inventoryMenu) {
            return false;
        }
        int index = hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND;
        if (!OPEN_LIMIT.tryAcquire(player.getUUID())) {
            return false;
        }
        if (HeldGrindstone.freesWearer(player, hand)) {
            return true;
        }
        Result result = open(player, kind, new PortableRoot.InventorySlot(index), List.of(), false, false);
        if (!result.opened()) {
            player.sendOverlayMessage(result.message());
        }
        return result.opened();
    }

    /** The {@code /shulker} command: the box or ender chest in the main hand, else the offhand. */
    public static Result openHeld(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            PortableKind kind = PortableKind.of(player.getItemInHand(hand));
            if (kind != null && kind != PortableKind.CRAFTING_STATION) {
                if (!kind.enabled()) {
                    return disabled();
                }
                if (!OPEN_LIMIT.tryAcquire(player.getUUID())) {
                    return tooFast();
                }
                int index = hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND;
                return open(player, kind, new PortableRoot.InventorySlot(index), List.of(), false, false);
            }
        }
        return new Result(INVALID, message("not_holding", "Hold a shulker box or ender chest to open it."));
    }

    /**
     * Called before any container click is handled. A right-click with an empty cursor on a shulker box, or on an
     * ender chest or crafting station item of the player's own, is turned into an open request and the click itself is dropped.
     * The box opens once the click packet is fully handled, so the old screen is put back in sync first.
     */
    public static boolean interceptClick(AbstractContainerMenu menu, int slotIndex, int button, ContainerInput input,
                                         ServerPlayer player) {
        if (input != ContainerInput.PICKUP || button != 1 || slotIndex < 0 || slotIndex >= menu.slots.size()
                || !menu.getCarried().isEmpty() || player.isSpectator() || !player.isAlive()) {
            return false;
        }
        Slot slot = menu.slots.get(slotIndex);
        if (slot instanceof LockedSlot) {
            return false;
        }
        PortableKind kind = PortableKind.of(slot.getItem());
        if (kind == null || !kind.enabled()) {
            return false;
        }
        ClickTarget target = clickedTarget(menu, slot, kind, player);
        if (target == null) {
            return false;
        }
        if (!OPEN_LIMIT.tryAcquire(player.getUUID())) {
            player.sendOverlayMessage(tooFast().message());
            return true;
        }
        PENDING.put(player.getUUID(), new PendingOpen(kind, target, menu == player.inventoryMenu, player.level().getServer().getTickCount()));
        return true;
    }

    private static ClickTarget clickedTarget(AbstractContainerMenu menu, Slot slot, PortableKind kind, ServerPlayer player) {
        int index = slot.getContainerSlot();
        if (slot.container == player.getInventory()) {
            boolean storageSlot = index >= 0 && index < Inventory.INVENTORY_SIZE || index == Inventory.SLOT_OFFHAND;
            return storageSlot ? ClickTarget.direct(new PortableRoot.InventorySlot(index)) : null;
        }
        if (slot.container == player.getEnderChestInventory()) {
            return ClickTarget.direct(new PortableRoot.EnderSlot(index));
        }
        if (slot.container instanceof PortableMenus.ItemContainer opened && kind != PortableKind.SHULKER_BOX) {
            // An ender chest or station carried in an opened box of the player's own: reached through the box, so the box
            // stays where it is. One in a box that sits in a chest isn't the player's own.
            PortableSession box = opened.session();
            if (box == null || !ServerConfig.get().nestedOpening || box.root() instanceof PortableRoot.ContainerSlot
                    || box.nestedSteps().size() + 2 > ContainerPath.MAX_STEPS) {
                return null;
            }
            List<ContainerPath.Step> steps = new ArrayList<>(box.nestedSteps());
            steps.add(new ContainerPath.Step(ContainerPath.SHULKER_BOX, index));
            return new ClickTarget(box.root(), steps, box.needsCarriedEnderChest());
        }
        // Other storage, such as a chest: shulker boxes open, but an ender chest or station item lying in a chest is
        // not the player's own, so it keeps its normal right-click.
        return kind == PortableKind.SHULKER_BOX && isStorageMenu(menu)
                ? ClickTarget.direct(new PortableRoot.ContainerSlot(slot.container, index)) : null;
    }

    private static boolean isStorageMenu(AbstractContainerMenu menu) {
        return menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu || menu instanceof HopperMenu || menu instanceof DispenserMenu;
    }

    /** Runs a right-click open recorded by {@link #interceptClick}, once its click packet has been handled. */
    public static void runPendingOpen(ServerPlayer player) {
        PendingOpen pending = PENDING.remove(player.getUUID());
        // Only the click packet that recorded it may run it; anything older is dropped.
        if (pending == null || pending.tick() != player.level().getServer().getTickCount()) {
            return;
        }
        ClickTarget target = pending.target();
        Result result = open(player, pending.kind(), target.root(), target.nestedSteps(), target.needsCarriedEnderChest(),
                pending.returnToInventory());
        if (!result.opened()) {
            player.sendOverlayMessage(result.message());
        }
    }

    /** A modded client says its next open request comes from its inventory screen. */
    public static void markReturnHint(ServerPlayer player) {
        RETURN_HINT.put(player.getUUID(), true);
    }

    /**
     * A modded client right-clicked a station in its creative inventory, where clicks never reach the server. Boxes
     * and ender chests take the wheel protocol's way instead.
     */
    public static void openStationRequest(ServerPlayer player, int inventoryIndex) {
        boolean returnToInventory = RETURN_HINT.remove(player.getUUID()) != null;
        ContainerPath path = ContainerPath.of(new ContainerPath.Step(ContainerPath.PLAYER_INVENTORY, inventoryIndex));
        Result result;
        if (!OPEN_LIMIT.tryAcquire(player.getUUID())) {
            result = tooFast();
        } else if (!path.isWellFormed()) {
            return;
        } else if (!PortableKind.CRAFTING_STATION.enabled()) {
            result = disabled();
        } else {
            result = open(player, PortableKind.CRAFTING_STATION, new PortableRoot.InventorySlot(inventoryIndex), List.of(), false,
                    returnToInventory);
        }
        if (!result.opened()) {
            player.sendOverlayMessage(result.message());
        }
    }

    // The wheel protocol

    public static boolean allowListRequest(ServerPlayer player) {
        return LIST_LIMIT.tryAcquire(player.getUUID());
    }

    /** Handles the protocol's {@code open} request. */
    public static Result openRequest(ServerPlayer player, int kindId, ContainerPath path, long fingerprint) {
        boolean returnToInventory = RETURN_HINT.remove(player.getUUID()) != null;
        if (!OPEN_LIMIT.tryAcquire(player.getUUID())) {
            return tooFast();
        }
        PortableKind kind = PortableKind.byId(kindId);
        if (kind == null || !path.isWellFormed()) {
            return new Result(INVALID, message("invalid", "That request couldn't be understood."));
        }
        if (!kind.enabled()) {
            return disabled();
        }
        boolean nested = path.depth() > 1 || path.startsInEnderChest();
        if (nested && !ServerConfig.get().nestedOpening) {
            return disabled();
        }
        if (player.isSpectator() || !player.isAlive()) {
            return notAllowed();
        }
        if (path.startsInEnderChest() && !EnderChestAccess.carriesEnderChest(player)) {
            return new Result(NOT_ALLOWED, message("needs_ender_chest", "Carry an ender chest to reach its contents."));
        }
        PortableRoot root = path.first().container() == ContainerPath.PLAYER_INVENTORY
                ? new PortableRoot.InventorySlot(path.first().index())
                : new PortableRoot.EnderSlot(path.first().index());
        List<ContainerPath.Step> nestedSteps = path.steps().subList(1, path.depth());
        List<ItemStack> chain = PortableItems.RESOLVER.resolve(root.stack(player), nestedSteps);
        if (chain == null || PortableKind.of(chain.getLast()) != kind
                || PortableItems.RESOLVER.fingerprint(chain) != fingerprint) {
            return stale();
        }
        return open(player, kind, root, nestedSteps, path.startsInEnderChest(), returnToInventory);
    }

    /** Every shulker box and ender chest the player could open, for the protocol's {@code list} reply. */
    public static List<ListedItem> listOpenable(ServerPlayer player, int limit) {
        List<ListedItem> found = new ArrayList<>();
        boolean nested = ServerConfig.get().nestedOpening;
        Inventory inventory = player.getInventory();
        for (int index = 0; index < Inventory.INVENTORY_SIZE; index++) {
            collect(ContainerPath.of(new ContainerPath.Step(ContainerPath.PLAYER_INVENTORY, index)), List.of(inventory.getItem(index)), nested, found, limit);
        }
        collect(ContainerPath.of(new ContainerPath.Step(ContainerPath.PLAYER_INVENTORY, Inventory.SLOT_OFFHAND)),
                List.of(inventory.getItem(Inventory.SLOT_OFFHAND)), nested, found, limit);
        if (nested && EnderChestAccess.carriesEnderChest(player)) {
            var ender = player.getEnderChestInventory();
            for (int index = 0; index < ender.getContainerSize(); index++) {
                collect(ContainerPath.of(new ContainerPath.Step(ContainerPath.ENDER_CHEST, index)), List.of(ender.getItem(index)), true, found, limit);
            }
        }
        return found;
    }

    /** One openable item found for the list. */
    public record ListedItem(PortableKind kind, ContainerPath path, ItemStack display, long fingerprint) {
    }

    /**
     * The item as the list shows it. A box's contents are emptied: a client only draws the icon and name, and a
     * full box of written books or enchanted gear can weigh kilobytes, sent again for every box on every request.
     * The component itself stays, so models that check for it still match.
     */
    private static ItemStack displayCopy(ItemStack stack) {
        ItemStack display = stack.copy();
        if (display.has(DataComponents.CONTAINER)) {
            display.set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        }
        return display;
    }

    private static void collect(ContainerPath path, List<ItemStack> chain, boolean nested, List<ListedItem> found, int limit) {
        ItemStack stack = chain.getLast();
        if (stack.isEmpty() || found.size() >= limit) {
            return;
        }
        PortableKind kind = PortableKind.of(stack);
        boolean directlyHeld = path.depth() == 1 && !path.startsInEnderChest();
        // Boxes never sit inside boxes or bundles, so a box only opens straight from its slot.
        boolean openableBox = kind == PortableKind.SHULKER_BOX && path.depth() == 1 && (directlyHeld || nested);
        boolean openableEnder = kind == PortableKind.ENDER_CHEST && (directlyHeld || nested);
        if ((openableBox || openableEnder) && kind.enabled()) {
            found.add(new ListedItem(kind, path, displayCopy(stack), PortableItems.RESOLVER.fingerprint(chain)));
        }
        if (!nested || path.depth() >= ContainerPath.MAX_STEPS) {
            return;
        }
        int container = PortableItems.isBundle(stack) ? ContainerPath.BUNDLE
                : PortableItems.isShulkerBox(stack) ? ContainerPath.SHULKER_BOX : -1;
        if (container < 0) {
            return;
        }
        for (int index = 0; index <= ContainerPath.MAX_NESTED_INDEX && found.size() < limit; index++) {
            ItemStack child = PortableItems.TREE.child(stack, container, index);
            if (child == null) {
                break;
            }
            if (child.isEmpty()) {
                continue;
            }
            List<ItemStack> childChain = new ArrayList<>(chain);
            childChain.add(child);
            collect(path.child(new ContainerPath.Step(container, index)), childChain, true, found, limit);
        }
    }

    // Opening

    /**
     * Opens the item at {@code root} plus {@code nestedSteps}. The screen that was open before, if it was a
     * chest, box or another opened item, becomes the screen to go back to when this one closes.
     */
    static Result open(ServerPlayer player, PortableKind kind, PortableRoot root, List<ContainerPath.Step> nestedSteps,
                       boolean needsCarriedEnderChest, boolean returnToInventory) {
        return open(player, kind, root, nestedSteps, needsCarriedEnderChest, returnToInventory, captureParent(player), false);
    }

    private static Result open(ServerPlayer player, PortableKind kind, PortableRoot root, List<ContainerPath.Step> nestedSteps,
                               boolean needsCarriedEnderChest, boolean returnToInventory, ParentScreen parent, boolean goingBack) {
        if (player.isSpectator() || !player.isAlive()) {
            return notAllowed();
        }
        if (nestedSteps.size() + 1 > ContainerPath.MAX_STEPS || !root.reachable(player)) {
            return stale();
        }
        List<ItemStack> chain = PortableItems.RESOLVER.resolve(root.stack(player), nestedSteps);
        if (chain == null || PortableKind.of(chain.getLast()) != kind) {
            return stale();
        }
        ItemStack target = chain.getLast();
        if (kind == PortableKind.SHULKER_BOX && !unlocked(player, target)) {
            return new Result(NOT_ALLOWED, Component.translatable("container.isLocked", target.getHoverName()));
        }

        // The old screen ends on the server as usual, but its client isn't told to close it: that would grab the mouse
        // and put the pointer in the middle of the window before the new screen shows.
        boolean replacing = player.containerMenu != player.inventoryMenu;
        int replacedId = player.containerMenu.containerId;
        if (replacing) {
            player.doCloseContainer();
        }
        PortableSession session = null;
        try {
            session = openScreen(player, kind, root, nestedSteps, needsCarriedEnderChest, returnToInventory, parent);
        } finally {
            if (session == null && replacing && player.containerMenu == player.inventoryMenu) {
                // Nothing took the old screen's place, so its client must be told after all.
                player.connection.send(new ClientboundContainerClosePacket(replacedId));
            }
        }
        if (session == null) {
            return stale();
        }
        ACTIVE.put(player.getUUID(), session);
        PortableSounds.opened(session);
        if (!goingBack && ServerConfig.get().openingCounts) {
            player.awardStat(openedStatistic(session));
        }
        OpenedItemPayload.send(player, player.containerMenu);
        return new Result(OPENED, message("opened", "Opened."));
    }

    /**
     * Opens the screen itself, with no other one in the way. The item is looked up again first: closing the old screen
     * can give items back to the inventory. Returns null if it can't be opened after all.
     */
    private static PortableSession openScreen(ServerPlayer player, PortableKind kind, PortableRoot root,
                                              List<ContainerPath.Step> nestedSteps, boolean needsCarriedEnderChest,
                                              boolean returnToInventory, ParentScreen parent) {
        List<ItemStack> chain = PortableItems.RESOLVER.resolve(root.stack(player), nestedSteps);
        if (chain == null || PortableKind.of(chain.getLast()) != kind) {
            return null;
        }
        PortableSession session = new PortableSession(player, kind, root, nestedSteps, needsCarriedEnderChest, parent,
                returnToInventory, chain);
        MenuProvider provider;
        if (kind == PortableKind.SHULKER_BOX) {
            if (session.target().has(DataComponents.CONTAINER_LOOT) && !generateLoot(player, session)) {
                return null;
            }
            PortableMenus.ItemContainer container = new PortableMenus.ItemContainer(PortableItems.shulkerContents(session.target()));
            container.attach(session);
            provider = new SimpleMenuProvider((id, inventory, ignored) ->
                    new PortableMenus.ShulkerMenu(id, inventory, container, session), boxTitle(session.target()));
        } else if (kind == PortableKind.CRAFTING_STATION) {
            CraftingStation station = CraftingStation.of(session.target());
            provider = new SimpleMenuProvider((id, inventory, ignored) -> station.createMenu(id, inventory, session), station.title());
        } else {
            provider = new SimpleMenuProvider((id, inventory, ignored) ->
                    new PortableMenus.EnderChestMenu(id, inventory, session), Component.translatable("container.enderchest"));
        }
        player.openMenu(provider);
        return player.containerMenu instanceof PortableMenus.PortableMenu opened && opened.session() == session ? session : null;
    }

    /**
     * What the box says above its slots when it is placed: its own name if it was renamed or is no box of the game's,
     * such as a Turtle Shell Box or another mod's box, and "Shulker Box" for the game's boxes in every colour.
     */
    static Component boxTitle(ItemStack box) {
        boolean ownName = box.has(DataComponents.CUSTOM_NAME) || TurtleShellBox.isTurtleShellBox(box)
                || !Identifier.DEFAULT_NAMESPACE.equals(BuiltInRegistries.ITEM.getKey(box.getItem()).getNamespace());
        return ownName ? box.getHoverName() : Component.translatable("container.shulkerBox");
    }

    /** The statistic the placed block counts. */
    private static Identifier openedStatistic(PortableSession session) {
        return switch (session.kind()) {
            case SHULKER_BOX -> Stats.OPEN_SHULKER_BOX;
            case ENDER_CHEST -> Stats.OPEN_ENDERCHEST;
            case CRAFTING_STATION -> CraftingStation.of(session.target()).statistic();
        };
    }

    private static boolean unlocked(ServerPlayer player, ItemStack box) {
        LockCode lock = box.get(DataComponents.LOCK);
        return lock == null || lock.canUnlock(player) || lock.unlocksWith(player.getOffhandItem());
    }

    /** A box from a loot chest that was never opened fills itself, once, the first time it is opened. */
    private static boolean generateLoot(ServerPlayer player, PortableSession session) {
        SeededContainerLoot loot = session.target().get(DataComponents.CONTAINER_LOOT);
        ServerLevel level = player.level();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(loot.lootTable());
        PortableMenus.ItemContainer filled = new PortableMenus.ItemContainer(PortableItems.shulkerContents(session.target()));
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(player.blockPosition()))
                .withLuck(player.getLuck())
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .create(LootContextParamSets.CHEST);
        table.fill(filled, params, loot.seed());
        return session.commitTarget(box -> {
            box.remove(DataComponents.CONTAINER_LOOT);
            box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(filled.getItems()));
        });
    }

    /** Remembers the screen that is open now, if it's one the player can be sent back to. */
    private static ParentScreen captureParent(ServerPlayer player) {
        AbstractContainerMenu current = player.containerMenu;
        if (current == player.inventoryMenu) {
            return null;
        }
        if (current instanceof PortableMenus.PortableMenu portable) {
            return new ParentScreen.Portable(portable.session());
        }
        OpenedProvider opened = LAST_PROVIDER.get(player.getUUID());
        if (opened == null || opened.containerId() != current.containerId || !isStorageMenu(current)) {
            return null;
        }
        EnderChestBlockEntity enderChestBlock = null;
        if (current instanceof ChestMenu chest && chest.getContainer() == player.getEnderChestInventory()) {
            enderChestBlock = ((PlayerEnderChestContainerAccessor) player.getEnderChestInventory()).vanillaPlus$activeChest();
        }
        return new ParentScreen.Provider(opened.provider(), enderChestBlock);
    }

    /** Called whenever the server opens a menu, so the screen can be reopened after a box opened from it. */
    public static void rememberProvider(ServerPlayer player, MenuProvider provider, int containerId) {
        LAST_PROVIDER.put(player.getUUID(), new OpenedProvider(containerId, provider));
    }

    /** Opens a fresh copy of a closed session, if its item is still exactly where it was. */
    static void reopen(PortableSession closed) {
        ServerPlayer player = closed.player();
        if (!closed.reachable() || !closed.structureIntact()) {
            return;
        }
        open(player, closed.kind(), closed.root(), closed.nestedSteps(), closed.needsCarriedEnderChest(),
                closed.returnToInventory(), closed.parent(), true);
    }

    /** Opens the player's ender chest from any carried ender chest item. */
    static void openCarriedEnderChest(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int index = 0; index < Inventory.INVENTORY_SIZE; index++) {
            if (PortableItems.isEnderChest(inventory.getItem(index))) {
                open(player, PortableKind.ENDER_CHEST, new PortableRoot.InventorySlot(index), List.of(), false, false, null, true);
                return;
            }
        }
        if (PortableItems.isEnderChest(inventory.getItem(Inventory.SLOT_OFFHAND))) {
            open(player, PortableKind.ENDER_CHEST, new PortableRoot.InventorySlot(Inventory.SLOT_OFFHAND), List.of(), false, false, null, true);
        }
    }

    // Closing

    /** The menu of {@code session} went away, for whatever reason. */
    static void sessionClosed(PortableSession session) {
        session.end();
        ACTIVE.remove(session.player().getUUID(), session);
        PortableSounds.closed(session);
        OpenHints.closed(session);
    }

    /** Sounds and slot refreshes that wait until everything a player did this tick has happened. */
    public static void endOfTick(MinecraftServer server) {
        PortableSounds.flush();
        OpenHints.refreshClosed(server);
    }

    /**
     * The items around an open session changed. The click in progress is dropped and the screen closes on the next
     * tick, through the menu's validity check, so the click packet can finish against the menu it was meant for.
     */
    static void closeBecauseInvalid(PortableSession session) {
        session.end();
    }

    /** The player closed a screen themselves. Go back to where an opened box came from. */
    public static void afterClientClose(ServerPlayer player, AbstractContainerMenu closed) {
        if (!(closed instanceof PortableMenus.PortableMenu portable)) {
            return;
        }
        PortableSession session = portable.session();
        if (session.parent() != null) {
            session.parent().reopen(player);
        } else if (session.returnToInventory() && ServerPlayNetworking.canSend(player, ReturnToInventoryPayload.TYPE)) {
            ServerPlayNetworking.send(player, ReturnToInventoryPayload.INSTANCE);
        }
    }

    /** Closes any opened box right away, for example on death or when the player changes dimension. */
    public static void closeNow(ServerPlayer player) {
        if (player.containerMenu instanceof PortableMenus.PortableMenu) {
            player.closeContainer();
        }
    }

    /**
     * Closes every opened item while the server can still give back what a station's grid or a cursor holds: players
     * are saved before they are disconnected when the server stops. A server that failed while starting stops without
     * ever having had a player list.
     */
    public static void closeAll(MinecraftServer server) {
        if (server.getPlayerList() == null) {
            return;
        }
        server.getPlayerList().getPlayers().forEach(PortableOpening::closeNow);
    }

    /** Closes open boxes of a kind that was just switched off. */
    public static void closeDisabled(ServerPlayer player) {
        if (player.containerMenu instanceof PortableMenus.PortableMenu portable && !portable.session().kind().enabled()) {
            player.closeContainer();
        }
    }

    public static void forget(ServerPlayer player) {
        UUID id = player.getUUID();
        if (player.containerMenu instanceof PortableMenus.PortableMenu) {
            player.doCloseContainer();
        }
        ACTIVE.remove(id);
        PENDING.remove(id);
        LAST_PROVIDER.remove(id);
        RETURN_HINT.remove(id);
        OPEN_LIMIT.forget(id);
        LIST_LIMIT.forget(id);
    }

    /** True when {@code stack} is the slot stack of an open session, so pickups don't write into it behind its back. */
    public static boolean isOpenRoot(ServerPlayer player, ItemStack stack) {
        PortableSession session = ACTIVE.get(player.getUUID());
        return session != null && !session.ended() && session.rootStack() == stack;
    }

    // Messages

    static Component message(String key, String fallback) {
        return Component.translatableWithFallback("vanilla_plus_features.open." + key, fallback);
    }

    private static Result disabled() {
        return new Result(UNSUPPORTED, message("disabled", "Opening this from your inventory is turned off on this server."));
    }

    private static Result stale() {
        return new Result(STALE, message("stale", "That item moved or changed. Try again."));
    }

    private static Result notAllowed() {
        return new Result(NOT_ALLOWED, message("not_allowed", "You can't open that right now."));
    }

    private static Result tooFast() {
        return new Result(NOT_ALLOWED, message("too_fast", "Slow down a little."));
    }
}
