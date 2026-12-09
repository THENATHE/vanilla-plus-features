package com.thenathe.vanillaplus.shop;

import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import com.thenathe.vanillaplus.mixin.protection.CompoundContainerAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.inventory.ChestMenu;
import com.thenathe.vanillaplus.protection.claim.FieldService;
import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import java.util.*;

public final class ShopService {
    public static final ShopStore STORE = new ShopStore();
    private static final Map<UUID, Long> LAST_TRADE = new HashMap<>();
    private ShopService() {}
    public static void register() {
        ShopAdmin.register();
        ShopLifecycle.register();
        ShopSignColors.register();
        ShopClusters.register();
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!ProtectionAndShops.shopsEnabled()) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) return InteractionResult.PASS;
            ShopRecord record = at(sl, hit.getBlockPos());
            if (record != null) {
                if (sp.isSpectator()) return InteractionResult.FAIL;
                if (hand != InteractionHand.MAIN_HAND) return InteractionResult.SUCCESS_SERVER;
                if (sp.isShiftKeyDown() && canEdit(sp, record) && sl.getBlockEntity(hit.getBlockPos()) instanceof SignBlockEntity sign) {
                    // Always edit the registered face. Back text never defines a second shop or owner.
                    if (!sign.isWaxed()) sp.openTextEdit(sign, record.front ? net.minecraft.world.level.block.entity.SignTextSlot.FRONT : net.minecraft.world.level.block.entity.SignTextSlot.BACK);
                    else error(sp, "This sign is waxed. Break and replace it to change it.");
                } else if (!record.locked) trade(sp, record, true);
                else message(sp, "Chest access: " + String.join(", ", accessNames(linkedRecords(sl, record))) + ".");
                return InteractionResult.SUCCESS_SERVER;
            }
            if (!canAccess(sp, sl, hit.getBlockPos(), true)) return InteractionResult.FAIL;
            if (sl.getBlockEntity(hit.getBlockPos()) instanceof SignBlockEntity sign && marked(sign)) {
                error(sp, "This sign is not active. Its creator must edit and save it to finish setup.");
                // An unregistered sign can still be edited normally.
            }
            return InteractionResult.PASS;
        });
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
            if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) return InteractionResult.PASS;
            ShopRecord record = at(sl, pos);
            if (record == null || record.locked) return InteractionResult.PASS;
            if (sp.isSpectator()) return InteractionResult.FAIL;
            if (sp.isShiftKeyDown() && (record.canManage(sp) || ShopAdmin.active(sp))) return InteractionResult.PASS;
            if (hand == InteractionHand.MAIN_HAND && record.mode() != ShopSignMode.DONATE) trade(sp, record, false);
            else if (hand == InteractionHand.MAIN_HAND) message(sp, "Hold an item in your main hand and right-click to donate it.");
            return InteractionResult.FAIL;
        });

    }
    public static void clear() { STORE.clear(); LAST_TRADE.clear(); ShopAdmin.clear(); ShopLifecycle.clear(); ShopSignColors.clear(); ShopClusters.clear(); }
    public static ShopRecord at(ServerLevel level, BlockPos pos) { return STORE.at(FieldService.dimension(level), pos.asLong()); }
    public static Set<ShopRecord> protecting(ServerLevel level, BlockPos pos) {
        ShopClusters.ensure(level);
        Set<ShopRecord> found = new LinkedHashSet<>(STORE.protecting(FieldService.dimension(level), pos.asLong()));
        found.addAll(ShopClusters.pendingGuards(level, pos));
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            found.addAll(STORE.protecting(FieldService.dimension(level), ChestBlock.getConnectedBlockPos(pos, state).asLong()));
        }
        return found;
    }
    /** Union signs on either half of a chest; unrelated supports never join access lists. */
    public static Set<ShopRecord> linkedRecords(ServerLevel level, ShopRecord seed) {
        Set<ShopRecord> result = new LinkedHashSet<>();
        Set<Long> visited = new HashSet<>();
        Deque<ShopRecord> pending = new ArrayDeque<>();
        pending.add(seed);
        while (!pending.isEmpty()) {
            ShopRecord record = pending.removeFirst();
            if (!result.add(record)) continue;
            for (long position : accessPositions(level, record)) {
                if (!visited.add(position)) continue;
                for (ShopRecord candidate : STORE.protecting(record.dimension, position)) {
                    if (candidate.chests.contains(position) || candidate.clusterChests.contains(position) || Objects.equals(candidate.chest, position)) pending.add(candidate);
                }
            }
        }
        return result;
    }
    public static Set<Long> accessPositions(ServerLevel level, ShopRecord record) {
        Set<Long> positions = chestPositions(level, record);
        if (record.allChests) positions.addAll(record.clusterChests);
        return positions;
    }
    public static Set<Long> chestPositions(ServerLevel level, ShopRecord record) {
        Set<Long> positions = new LinkedHashSet<>(record.chests);
        if (record.chest != null) positions.add(record.chest);
        for (long position : List.copyOf(positions)) {
            BlockPos pos = BlockPos.of(position);
            if (!level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                BlockPos other = ChestBlock.getConnectedBlockPos(pos, state);
                if (level.hasChunkAt(other) && level.getBlockState(other).is(state.getBlock())) positions.add(other.asLong());
            }
        }
        return positions;
    }
    public static List<String> accessNames(Collection<ShopRecord> records) {
        Map<String, String> names = new TreeMap<>();
        for (ShopRecord record : records) {
            names.putIfAbsent(record.ownerName.toLowerCase(Locale.ROOT), record.ownerName);
            if (record.locked) for (String name : record.members) names.putIfAbsent(name.toLowerCase(Locale.ROOT), name);
        }
        return List.copyOf(names.values());
    }
    public static boolean hasExplicitAccess(ServerPlayer player, Collection<ShopRecord> records) {
        return records.stream().anyMatch(record -> record.canAccess(player));
    }
    public static boolean isProtected(ServerLevel level, BlockPos pos) { return !protecting(level, pos).isEmpty(); }
    /** Claim access override is limited to actual registered signs and chests, including newly joined halves. */
    public static boolean adminAccess(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (!ShopAdmin.active(player)) return false;
        for (ShopRecord record : protecting(level, pos)) {
            if (record.sign == pos.asLong() || record.chests.contains(pos.asLong()) || record.clusterChests.contains(pos.asLong())) return true;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                && record.chests.contains(ChestBlock.getConnectedBlockPos(pos, state).asLong())) return true;
        }
        return false;
    }
    public static boolean canAccess(ServerPlayer player, ServerLevel level, BlockPos pos, boolean notify) {
        if (ShopAdmin.active(player)) return true;
        Set<ShopRecord> checked = new HashSet<>();
        for (ShopRecord record : protecting(level, pos)) {
            if (checked.contains(record)) continue;
            Set<ShopRecord> group = linkedRecords(level, record);
            checked.addAll(group);
            if (!hasExplicitAccess(player, group) && !group.stream().allMatch(guard -> inheritedAccess(player, level, pos, guard))) {
                if (notify) error(player, "Chest access is limited to: " + String.join(", ", accessNames(group)) + ".");
                return false;
            }
        }
        return true;
    }
    private static boolean inheritedAccess(ServerPlayer player, ServerLevel level, BlockPos pos, ShopRecord record) {
        if (!FieldService.claimAllowsLockedChest(player, level, pos)) return false;
        for (long chest : accessPositions(level, record)) if (!FieldService.claimAllowsLockedChest(player, level, BlockPos.of(chest))) return false;
        BlockState state = level.getBlockState(pos);
        return !(state.getBlock() instanceof ChestBlock) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE
            || FieldService.claimAllowsLockedChest(player, level, ChestBlock.getConnectedBlockPos(pos, state));
    }
    public static boolean canUseContainer(ServerPlayer player, Container container) {
        if (container instanceof BlockEntity be) return canAccess(player, player.level(), be.getBlockPos(), false);
        if (container instanceof CompoundContainerAccessor pair)
            return canUseContainer(player, pair.preciousStones$first()) && canUseContainer(player, pair.preciousStones$second());
        return true;
    }
    public static boolean canBreak(ServerPlayer player, ServerLevel level, BlockPos pos, boolean notify) {
        if (ShopAdmin.active(player)) return true;
        ShopRecord sign = at(level, pos);
        if (sign != null && !sign.locked && !sign.canManage(player)) {
            if (notify) error(player, "Only " + sign.ownerName + " can remove this shop sign. Chest access: "
                + String.join(", ", accessNames(linkedRecords(level, sign))) + ".");
            return false;
        }
        Set<ShopRecord> checked = new HashSet<>();
        for (ShopRecord record : protecting(level, pos)) {
            if (checked.contains(record)) continue;
            Set<ShopRecord> group = linkedRecords(level, record);
            checked.addAll(group);
            if (!hasExplicitAccess(player, group)) {
                if (notify) error(player, "This chest and its locks are protected. Players: " + String.join(", ", accessNames(group)) + ".");
                return false;
            }
        }
        return true;
    }
    public static boolean canPlaceChest(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (!ShopClusters.canPlace(player, level, pos)) return false;
        if (ShopAdmin.active(player)) return true;
        // Prevent extending another owner's single chest, including sneak-placed halves.
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos neighbor = pos.relative(direction);
            if (level.getBlockState(neighbor).getBlock() instanceof ChestBlock && !canBreak(player, level, neighbor, true)) return false;
        }
        return true;
    }
    public static boolean canEdit(ServerPlayer player, ShopRecord record) {
        return ShopAdmin.active(player) || (record.locked
            ? hasExplicitAccess(player, linkedRecords(player.level(), record))
            : record.canManage(player) || isOp(player));
    }
    private static boolean isOp(ServerPlayer player) { return player.level().getServer().getPlayerList().isOp(new NameAndId(player.getGameProfile())); }
    public static boolean marked(SignBlockEntity sign) {
        return marker(sign.getText(net.minecraft.world.level.block.entity.SignTextSlot.FRONT)) || marker(sign.getText(net.minecraft.world.level.block.entity.SignTextSlot.BACK));
    }
    private static boolean marker(SignText text) {
        String first = text.getMessages(false).get(0).getString().strip();
        return ShopSignMode.parse(first) != null || isLockTitle(first);
    }
    public static boolean isLockTitle(String line) { return line.strip().equalsIgnoreCase("[Lock]") || line.strip().equalsIgnoreCase("[Locked]") || line.strip().equalsIgnoreCase("[All]"); }
    /** Called only after the vanilla editor UUID, wax and range checks have passed. */
    public static boolean updateSign(ServerPlayer player, SignBlockEntity sign, boolean front, List<String> lines) {
        if (!ProtectionAndShops.shopsEnabled()) return false;
        ServerLevel level = player.level();
        ShopRecord previous = at(level, sign.getBlockPos());
        ShopSignMode mode = ShopSignMode.parse(lines.get(0));
        boolean shop = mode != null;
        boolean locked = isLockTitle(lines.get(0));
        if (previous == null && !shop && !locked) return false;
        try {
            if (previous != null && (!canEdit(player, previous) || front != previous.front))
                throw new IllegalArgumentException("Only an attached player can edit a lock; shop signs require their owner or an operator.");
            if (!shop && !locked) throw new IllegalArgumentException("Use a shop title, [Vendor], [Store], [Barter], [Donate], or [Lock]/[Locked] on the first line; break the sign to remove it.");
            if (previous != null && (previous.locked != locked || previous.allChests != lines.get(0).strip().equalsIgnoreCase("[All]"))) throw new IllegalArgumentException("Break and replace the sign to change between a shop and a lock.");
            if (previous == null && (!ProtectionHandler.canPlace(player, level, sign.getBlockPos(), false)
                || !ProtectionHandler.canBreak(player, level, sign.getBlockPos(), false)))
                throw new IllegalArgumentException("You cannot create a shop or lock here.");
            ShopRecord record = new ShopRecord();
            record.dimension = FieldService.dimension(level);
            record.sign = sign.getBlockPos().asLong();
            record.front = front;
            NameAndId assigned = previous == null && (locked || (shop && !lines.get(3).strip().equalsIgnoreCase("[Server]")))
                ? ShopPlayers.resolve(player, lines.get(3)) : new NameAndId(player.getGameProfile());
            record.owner = previous == null ? assigned.id() : previous.owner;
            record.ownerName = previous == null ? assigned.name() : previous.ownerName;
            record.locked = locked;
            record.allChests = lines.get(0).strip().equalsIgnoreCase("[All]");
            record.lockTitle = record.allChests ? "[All]" : lines.get(0).strip().equalsIgnoreCase("[Lock]") ? "[Lock]" : "[Locked]";
            record.mode = mode == null ? ShopSignMode.DEFAULT : mode;
            record.serverShop = shop && mode != ShopSignMode.DONATE && lines.get(3).strip().equalsIgnoreCase("[Server]");
            if (record.serverShop && !isOp(player) && (previous == null || !previous.serverShop))
                throw new IllegalArgumentException("Only an operator can create a [Server] shop.");
            BlockPos chest = previous == null ? findChest(level, sign) : previous.chest == null ? findChest(level, sign) : BlockPos.of(previous.chest);
            if (chest == null && (!record.serverShop || locked)) throw new IllegalArgumentException("Attach this sign to a chest, or place the sign directly above one.");
            if (chest != null) {
                if (!(level.getBlockState(chest).getBlock() instanceof ChestBlock)) throw new IllegalArgumentException("The attached chest is missing. Replace the sign to reconnect it.");
                record.chest = chest.asLong();
                record.chests.add(chest.asLong());
                BlockState state = level.getBlockState(chest);
                if (state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) record.chests.add(ChestBlock.getConnectedBlockPos(chest, state).asLong());
                for (long position : record.chests) {
                    BlockPos part = BlockPos.of(position);
                    for (ShopRecord other : protecting(level, part)) {
                        Set<ShopRecord> group = linkedRecords(level, other);
                        if (previous == null && !ShopAdmin.active(player) && !hasExplicitAccess(player, group))
                            throw new IllegalArgumentException("Only an attached player can add signs to this chest. Players: " + String.join(", ", accessNames(group)) + ".");
                        if (!locked && group.stream().anyMatch(guard -> !guard.locked && guard != previous && !guard.owner.equals(record.owner)))
                            throw new IllegalArgumentException("Trading and donation signs sharing storage must keep the same shop owner.");
                    }
                    if (previous == null && !ProtectionHandler.canBreak(player, level, part, false))
                        throw new IllegalArgumentException("You cannot claim that chest.");
                }
            }
            if (record.allChests) record.clusterChests = new ArrayList<>(ShopClusters.validateCreation(player, level, chest));
            record.supports.addAll(supports(sign));
            for (long support : record.supports) {
                if ((previous == null || !previous.supports.contains(support))
                    && !ProtectionHandler.canBreak(player, level, BlockPos.of(support), false))
                    throw new IllegalArgumentException("You cannot attach this sign to a protected block.");
            }
            SignText.Mutable text = SignText.EMPTY.asMutable().setLine(0, Component.literal(locked ? record.lockTitle : record.mode().title()).withStyle(locked ? ChatFormatting.AQUA : ChatFormatting.GOLD));
            if (locked) {
                for (int line = 1; line <= 2; line++) {
                    String name = lines.get(line).strip();
                    if (!name.isEmpty() && !name.matches("[A-Za-z0-9_]{1,16}")) throw new IllegalArgumentException("Use one Minecraft player name on each middle line.");
                    if (!name.isEmpty()) record.members.add(name);
                    text = text.setLine(line, Component.literal(name).withStyle(ChatFormatting.GREEN));
                }
            } else if (mode == ShopSignMode.DONATE) {
                String filter = lines.get(1).strip();
                // Versions before optional filters put these instructions on line 2 automatically.
                if (previous != null && previous.mode() == ShopSignMode.DONATE && previous.donationItem == null
                    && filter.equals("Hold an item")
                    && (front ? sign.getText(net.minecraft.world.level.block.entity.SignTextSlot.FRONT) : sign.getText(net.minecraft.world.level.block.entity.SignTextSlot.BACK)).getMessages(false).get(1).getString().equals("Hold an item")) filter = "";
                if (!filter.isEmpty()) record.donationItem = ShopItems.parse("1 " + filter).id();
                text = text.setLine(1, Component.literal(filter))
                    .setLine(2, Component.literal("Right-click"));
            } else {
                ShopItems.Offer goods = ShopItems.parse(lines.get(1));
                ShopItems.Offer price = ShopItems.parse(lines.get(2));
                if (goods.item() == price.item()) throw new IllegalArgumentException("The item and currency must be different.");
                record.goods = goods.id(); record.goodsCount = goods.count();
                record.price = price.id(); record.priceCount = price.count();
                // Keep entered abbreviations visible; stored IDs and the setup message disambiguate the trade.
                text = text.setLine(1, Component.literal(lines.get(1).strip())).setLine(2, Component.literal(lines.get(2).strip()));
            }
            text = text.setLine(3, Component.literal(record.serverShop ? "[Server]" : record.ownerName).withStyle(record.serverShop ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GREEN));
            STORE.put(record);
            ShopClusters.changed(level, sign.getBlockPos());
            ShopClusters.ensure(level);
            sign.setText(text.asImmutable(), front ? net.minecraft.world.level.block.entity.SignTextSlot.FRONT : net.minecraft.world.level.block.entity.SignTextSlot.BACK);
            sign.setAllowedPlayerEditor(null);
            sign.setChanged();
            level.sendBlockUpdated(sign.getBlockPos(), sign.getBlockState(), sign.getBlockState(), 3);
            closeExistingViewers(level, record);
            ShopLifecycle.changed(player, previous, record);
            if (!locked) success(player, mode == ShopSignMode.DONATE ? "Donation chest ready. Accepts " + (record.donationItem == null ? "any item" : record.donationItem)
                    + ". Right-click to donate the whole stack in your main hand; nothing is given in return."
                : (record.serverShop ? "Server shop" : "Shop") + " ready: " + record.goodsCount + " " + record.goods + " for " + record.priceCount + " " + record.price + ". " + ShopInteraction.instructions(record.mode().byHeldItem(ProtectionAndShops.CONFIG.config().shopTradeByHeldItem), record.mode().buyOnly(ProtectionAndShops.CONFIG.config().shopBuyOnly)));
        } catch (IllegalArgumentException failure) {
            error(player, failure.getMessage());
        } catch (RuntimeException failure) {
            if (ProtectionAndShops.DEBUG.consoleEnabled()) ProtectionAndShops.LOGGER.error("[Shop] Could not save shop ownership.", failure);
            else ProtectionAndShops.LOGGER.error("[Shop] Could not save shop ownership. Check world data permissions; enable debug for details.");
            error(player, "The shop could not be saved. Please ask an operator to check the server.");
        }
        return true;
    }
    private static void closeExistingViewers(ServerLevel level, ShopRecord record) {
        // Close already-open vanilla menus so a new lock cannot leave an old chest session usable.
        for (ServerPlayer viewer : level.players()) {
            if (viewer.containerMenu instanceof ChestMenu menu && !canUseContainer(viewer, menu.getContainer())) viewer.closeContainer();
        }
    }
    private static List<Long> supports(SignBlockEntity sign) {
        BlockPos pos = sign.getBlockPos();
        BlockState state = sign.getBlockState();
        if (state.getBlock() instanceof WallSignBlock) return List.of(pos.relative(state.getValue(WallSignBlock.FACING).getOpposite()).asLong());
        if (state.getBlock() instanceof WallHangingSignBlock) {
            Direction side = state.getValue(WallHangingSignBlock.FACING).getClockWise();
            return List.of(pos.relative(side).asLong(), pos.relative(side.getOpposite()).asLong());
        }
        if (state.getBlock() instanceof CeilingHangingSignBlock) return List.of(pos.above().asLong());
        return List.of(pos.below().asLong());
    }
    private static BlockPos findChest(ServerLevel level, SignBlockEntity sign) {
        for (long support : supports(sign)) if (level.getBlockState(BlockPos.of(support)).getBlock() instanceof ChestBlock) return BlockPos.of(support);
        BlockPos below = sign.getBlockPos().below();
        return level.getBlockState(below).getBlock() instanceof ChestBlock ? below : null;
    }
    private static void trade(ServerPlayer player, ShopRecord record, boolean rightClick) {
        long tick = player.level().getGameTime();
        Long last = LAST_TRADE.put(player.getUUID(), tick);
        if (last != null && tick - last < 4) return;
        ServerLevel level = player.level();
        if (!(level.getBlockEntity(record.signPos()) instanceof SignBlockEntity)) { error(player, "This shop's sign is missing."); return; }
        if (record.mode() == ShopSignMode.DONATE) {
            if (rightClick) donate(player, record);
            return;
        }
        ShopItems.Offer goods;
        ShopItems.Offer price;
        try {
            goods = ShopItems.parse(record.goodsCount + " " + record.goods);
            price = ShopItems.parse(record.priceCount + " " + record.price);
        } catch (IllegalArgumentException failure) { error(player, "This shop needs its owner to update the item names."); return; }
        boolean buying;
        try {
            buying = ShopInteraction.buying(player.getMainHandItem(), goods, price, rightClick,
                record.mode().byHeldItem(ProtectionAndShops.CONFIG.config().shopTradeByHeldItem), record.mode().buyOnly(ProtectionAndShops.CONFIG.config().shopBuyOnly));
        } catch (IllegalArgumentException failure) { error(player, failure.getMessage()); return; }
        Container chest;
        try { chest = ShopClusters.inventory(level, record); }
        catch (IllegalArgumentException failure) { error(player, failure.getMessage()); return; }
        String error = ShopInventory.trade(player, chest, goods, price, buying, record.serverShop);
        if (error != null) { error(player, error); return; }
        String sale = (buying ? "Bought " : "Sold ") + goods.label() + " for " + price.label() + " at " + (record.serverShop ? "[Server]" : record.ownerName) + "'s shop.";
        success(player, sale);
        if (ProtectionAndShops.DEBUG.consoleEnabled()) {
            ProtectionAndShops.LOGGER.info("[Shop] {} {} ({} at {}, {}, {})", player.getGameProfile().name(), sale,
                record.dimension, record.signPos().getX(), record.signPos().getY(), record.signPos().getZ());
        } else ProtectionAndShops.LOGGER.info("[Shop] {} {}", player.getGameProfile().name(), sale);
    }
    private static void donate(ServerPlayer player, ShopRecord record) {
        ServerLevel level = player.level();
        if (record.chest == null) { error(player, "This donation sign needs an attached chest."); return; }
        BlockPos pos = BlockPos.of(record.chest);
        Container chest;
        try { chest = ShopClusters.inventory(level, record); }
        catch (IllegalArgumentException failure) { error(player, failure.getMessage()); return; }
        ItemStack offered = player.getMainHandItem().copy();
        if (!offered.isEmpty() && record.donationItem != null && !record.donationItem.isBlank()
            && !record.donationItem.equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(offered.getItem()).toString())) {
            error(player, "This donation chest only accepts " + record.donationItem + ". Hold that item in your main hand.");
            return;
        }
        String error = ShopDonations.donate(player, chest);
        if (error != null) { error(player, error); return; }
        String receipt = "Donated " + offered.getCount() + " " + offered.getHoverName().getString() + " to " + record.ownerName + ".";
        success(player, receipt);
        // Log registry IDs rather than player-controlled item names (which may contain newlines).
        String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(offered.getItem()).toString();
        if (ProtectionAndShops.DEBUG.consoleEnabled()) {
            ProtectionAndShops.LOGGER.info("[Shop] {} Donated {} {} to {} ({} at {}, {}, {})", player.getGameProfile().name(),
                offered.getCount(), itemId, record.ownerName, record.dimension, pos.getX(), pos.getY(), pos.getZ());
        } else ProtectionAndShops.LOGGER.info("[Shop] {} Donated {} {} to {}", player.getGameProfile().name(), offered.getCount(), itemId, record.ownerName);
    }
    public static void message(ServerPlayer player, String text) { player.sendSystemMessage(ShopMessages.info(text)); }
    public static void error(ServerPlayer player, String text) { player.sendSystemMessage(ShopMessages.error(text)); }
    public static void success(ServerPlayer player, String text) { player.sendSystemMessage(ShopMessages.success(text)); }
}
