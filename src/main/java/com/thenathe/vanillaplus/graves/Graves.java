package com.thenathe.vanillaplus.graves;

import com.mojang.serialization.Dynamic;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.network.ServerNetworking;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Graves: a player's items and experience go into a grave where they died instead of onto the ground, and come back
 * when they open it. A native take on lullaby6's Graves datapack, written from its behaviour.
 *
 * <p>Taking from a grave always removes its record first, in the same server tick, so the same contents can never
 * be handed out twice, whoever asks and however.
 */
public final class Graves {
    /** The datapack's opt-out tag; players who had it keep their choice. */
    public static final String NO_GRAVE_TAG = "graves.player.no_grave";
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    private static final int EQUIPMENT_SLOTS_START = Inventory.INVENTORY_SIZE;

    /** Set while this class changes a grave block itself, which the protections let through. */
    private static boolean changingBlocks;
    private static MinecraftServer cachedServer;
    private static GraveData cachedData;
    /** Where each player last took from a grave, and when, so the off-hand half of the same click does nothing. */
    private static final Map<UUID, LastTaken> LAST_TAKEN = new HashMap<>();
    /** Graves already reported as unreadable, so the despawn timer doesn't log them every second. */
    private static final Set<Integer> UNREADABLE = new HashSet<>();

    private record LastTaken(BlockPos pos, int tick) {
    }

    private Graves() {
    }

    // ---- looking graves up -----------------------------------------------------------------------

    public static GraveData data(MinecraftServer server) {
        if (cachedServer != server || cachedData == null) {
            cachedData = GraveData.get(server);
            cachedServer = server;
        }
        return cachedData;
    }

    public static void serverStopped() {
        cachedServer = null;
        cachedData = null;
        LAST_TAKEN.clear();
        UNREADABLE.clear();
        GraveDisplays.clear();
    }

    /** The grave at {@code pos}, or null. Only a running server's levels have graves. */
    public static Grave at(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        MinecraftServer server = serverLevel.getServer();
        GraveData data = server == cachedServer ? cachedData : null;
        if (data == null) {
            // Every block change asks, so the saved data is looked up once per server and kept.
            if (server.overworld() == null) {
                return null;
            }
            data = data(server);
        }
        return data.isEmpty() ? null : data.at(serverLevel.dimension().identifier(), pos);
    }

    /** True where something other than this class is about to change a grave block. */
    public static boolean isProtected(Level level, BlockPos pos) {
        return !changingBlocks && at(level, pos) != null;
    }

    public static ServerLevel level(MinecraftServer server, Grave grave) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, grave.dimension()));
    }

    // ---- making a grave ------------------------------------------------------------------------------

    /**
     * Called as a dying player's inventory is about to drop (so never with keepInventory). Items with Curse of
     * Vanishing are already gone by then, as in vanilla. Whatever goes into the grave leaves the inventory, and
     * the rest drops as usual.
     */
    public static void keepDeathDrops(ServerPlayer player, ServerLevel level) {
        ServerConfig config = ServerConfig.get();
        if (!config.graves || player.isSpectator()) {
            return;
        }
        GraveData data = data(level.getServer());
        if (data.optedOut(player.getUUID()) || player.entityTags().contains(NO_GRAVE_TAG)) {
            return;
        }

        RegistryOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        List<Grave.StoredItem> stored = new ArrayList<>();
        List<Runnable> takeFromPlayer = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            int inventorySlot = slot;
            store(inventorySlot, inventory.getItem(slot), ops, stored, takeFromPlayer,
                    () -> inventory.removeItemNoUpdate(inventorySlot));
        }
        // The cursor and the 2x2 crafting grid would otherwise drop when the dead player's screen closes.
        store(Grave.NO_SLOT, player.containerMenu.getCarried(), ops, stored, takeFromPlayer,
                () -> player.containerMenu.setCarried(ItemStack.EMPTY));
        if (player.containerMenu != player.inventoryMenu) {
            store(Grave.NO_SLOT, player.inventoryMenu.getCarried(), ops, stored, takeFromPlayer,
                    () -> player.inventoryMenu.setCarried(ItemStack.EMPTY));
        }
        var craftSlots = player.inventoryMenu.getCraftSlots();
        for (int slot = 0; slot < craftSlots.getContainerSize(); slot++) {
            int craftSlot = slot;
            store(Grave.NO_SLOT, craftSlots.getItem(slot), ops, stored, takeFromPlayer,
                    () -> craftSlots.removeItemNoUpdate(craftSlot));
        }
        int experience = config.graveKeepsExperience ? totalExperience(player) : 0;
        if (stored.isEmpty() && experience <= 0) {
            return;
        }

        BlockPos pos = GravePlacement.find(level, player.position(), config);
        if (pos == null) {
            LOGGER.info("No room for {}'s grave near {}; their items drop as usual", player.getGameProfile().name(), player.blockPosition());
            return;
        }
        Direction facing = player.getDirection();
        boolean waterlogged = level.getFluidState(pos).isSourceOfType(Fluids.WATER);
        if (!setGraveBlock(level, pos, GraveBlocks.state(facing, waterlogged))) {
            return;
        }
        Grave grave = new Grave(data.takeNextId(), player.getUUID(), player.getGameProfile().name(),
                level.dimension().identifier(), pos.immutable(), facing, List.copyOf(stored), experience, 0,
                SharedConstants.getCurrentVersion().dataVersion().version());
        data.put(grave);
        // Only now that the grave holds them do the items leave the player.
        takeFromPlayer.forEach(Runnable::run);
        if (experience > 0) {
            player.skipDropExperience();
        }
        if (config.graveDeathMessage) {
            player.sendSystemMessage(message("made", "Your items are in a grave at %s in %s.", coordinates(pos),
                    dimensionName(grave.dimension())));
        }
    }

    private static void store(int slot, ItemStack stack, RegistryOps<Tag> ops, List<Grave.StoredItem> stored,
                              List<Runnable> takeFromPlayer, Runnable take) {
        if (stack.isEmpty()) {
            return;
        }
        var encoded = ItemStack.CODEC.encodeStart(ops, stack);
        if (encoded.result().isPresent() && encoded.result().get() instanceof CompoundTag item) {
            stored.add(new Grave.StoredItem(slot, item));
            takeFromPlayer.add(take);
        } else {
            // An item that can't be saved stays with the player and drops as it would without graves.
            LOGGER.warn("Couldn't store {} in a grave; it drops instead", stack);
        }
    }

    /** All of a player's experience, in points, the way the datapack counts it. */
    static int totalExperience(Player player) {
        int level = player.experienceLevel;
        double points;
        if (level <= 16) {
            points = level * level + 6.0 * level;
        } else if (level <= 31) {
            points = 2.5 * level * level - 40.5 * level + 360;
        } else {
            points = 4.5 * level * level - 162.5 * level + 2220;
        }
        points += Math.round(player.experienceProgress * player.getXpNeededForNextLevel());
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0, Math.round(points)));
    }

    // ---- players and the grave block ------------------------------------------------------------

    /** Right-clicking a grave takes it, for its owner and operators. */
    public static InteractionResult use(Player player, Level level, InteractionHand hand, BlockPos pos) {
        if (level.isClientSide()) {
            // A client with the mod sends the click on without placing whatever is in the hand against the grave.
            return GraveBlocks.hasGraveShape(level.getBlockState(pos)) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        Grave grave = at(level, pos);
        if (grave == null) {
            LastTaken last = LAST_TAKEN.get(player.getUUID());
            boolean sameClick = last != null && last.pos().equals(pos) && last.tick() == serverPlayer.level().getServer().getTickCount();
            return sameClick ? InteractionResult.FAIL : InteractionResult.PASS;
        }
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return InteractionResult.FAIL;
        }
        if (!mayTake(serverPlayer, grave)) {
            refuse(serverPlayer, grave);
            return InteractionResult.FAIL;
        }
        boolean dropHere = player.isShiftKeyDown() && ServerConfig.get().graveSneakDropsAtGrave;
        takeFor(serverPlayer, grave, dropHere);
        return InteractionResult.SUCCESS;
    }

    /** Starting to mine someone else's grave is refused straight away, so nobody digs at it for nothing. */
    public static InteractionResult attack(Player player, Level level, BlockPos pos) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        Grave grave = at(level, pos);
        if (grave == null || mayTake(serverPlayer, grave)) {
            return InteractionResult.PASS;
        }
        refuse(serverPlayer, grave);
        return InteractionResult.FAIL;
    }

    /** Mining a grave to the end takes it, for the same players; the wall block itself never drops. */
    public static boolean beforeBreak(Level level, Player player, BlockPos pos) {
        Grave grave = at(level, pos);
        if (grave == null || !(player instanceof ServerPlayer serverPlayer)) {
            return true;
        }
        if (mayTake(serverPlayer, grave)) {
            takeFor(serverPlayer, grave, player.isShiftKeyDown() && ServerConfig.get().graveSneakDropsAtGrave);
        } else {
            refuse(serverPlayer, grave);
        }
        return false;
    }

    static boolean mayTake(ServerPlayer player, Grave grave) {
        return !ServerConfig.get().graveOwnerOnly || grave.owner().equals(player.getUUID())
                || ServerNetworking.mayEditSettings(player);
    }

    private static void refuse(ServerPlayer player, Grave grave) {
        player.sendOverlayMessage(message("not_yours", "This is %s's grave.", Component.literal(grave.ownerName())));
        ServerLevel level = level(player.level().getServer(), grave);
        if (level != null) {
            level.getChunkSource().blockChanged(grave.pos());
        }
    }

    // ---- taking from a grave ----------------------------------------------------------------------

    /**
     * The owner (or an operator) opens the grave. Armor and the offhand item go back on when that slot is empty,
     * other items go back to the slot they came from when it is empty, and the rest goes into the inventory, or
     * onto the grave's spot when {@code dropHere}. Experience always goes to the player.
     */
    static boolean takeFor(ServerPlayer player, Grave grave, boolean dropHere) {
        MinecraftServer server = player.level().getServer();
        List<ItemStack> stacks = readItems(server, grave);
        if (stacks == null) {
            player.sendSystemMessage(message("unreadable", "This grave holds items the server can't read, so it stays as it is. An operator can find the details in the server log."));
            return false;
        }
        if (!remove(server, grave)) {
            return false;
        }
        LAST_TAKEN.put(player.getUUID(), new LastTaken(grave.pos(), server.getTickCount()));
        ServerConfig config = ServerConfig.get();
        ServerLevel level = level(server, grave);
        if (config.graveEffects && level != null) {
            playEffects(level, grave.pos());
        }

        Inventory inventory = player.getInventory();
        List<ItemStack> rest = new ArrayList<>();
        for (int index = 0; index < stacks.size(); index++) {
            ItemStack stack = stacks.get(index);
            int slot = grave.items().get(index).slot();
            boolean equipment = slot >= EQUIPMENT_SLOTS_START && slot < inventory.getContainerSize();
            if (equipment && config.graveAutoEquip && inventory.getItem(slot).isEmpty()) {
                inventory.setItem(slot, stack);
            } else if (!dropHere && slot >= 0 && slot < EQUIPMENT_SLOTS_START && inventory.getItem(slot).isEmpty()) {
                inventory.setItem(slot, stack);
            } else {
                rest.add(stack);
            }
        }
        for (ItemStack stack : rest) {
            if (dropHere && level != null) {
                dropAt(level, grave.pos(), stack);
            } else {
                inventory.placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
            }
        }
        if (grave.experience() > 0) {
            player.giveExperiencePoints(grave.experience());
        }
        return true;
    }

    /** Despawning, or an operator's "loot": everything drops on the grave's spot, experience as orbs. */
    static boolean dropContents(MinecraftServer server, Grave grave) {
        List<ItemStack> stacks = readItems(server, grave);
        ServerLevel level = level(server, grave);
        if (stacks == null || level == null || !remove(server, grave)) {
            return false;
        }
        if (ServerConfig.get().graveEffects) {
            playEffects(level, grave.pos());
        }
        for (ItemStack stack : stacks) {
            dropAt(level, grave.pos(), stack);
        }
        if (grave.experience() > 0) {
            ExperienceOrb.award(level, Vec3.atCenterOf(grave.pos()), grave.experience());
        }
        return true;
    }

    /** An operator's "loot to inventory": everything goes into their own inventory, the rest at their feet. */
    static boolean giveContentsTo(ServerPlayer operator, Grave grave) {
        MinecraftServer server = operator.level().getServer();
        List<ItemStack> stacks = readItems(server, grave);
        if (stacks == null || !remove(server, grave)) {
            return false;
        }
        ServerLevel level = level(server, grave);
        if (ServerConfig.get().graveEffects && level != null) {
            playEffects(level, grave.pos());
        }
        for (ItemStack stack : stacks) {
            operator.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
        }
        if (grave.experience() > 0) {
            operator.giveExperiencePoints(grave.experience());
        }
        return true;
    }

    /** An operator's "clear": the grave and everything in it are gone. */
    static boolean destroy(MinecraftServer server, Grave grave) {
        return remove(server, grave);
    }

    private static void dropAt(ServerLevel level, BlockPos pos, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
        item.setNoPickUpDelay();
        if (ServerConfig.get().graveGlowingItems) {
            item.setGlowingTag(true);
        }
        level.addFreshEntity(item);
    }

    private static void playEffects(ServerLevel level, BlockPos pos) {
        Vec3 center = Vec3.atCenterOf(pos);
        level.sendParticles(ParticleTypes.SOUL, center.x, center.y, center.z, 40, 0.25, 0.45, 0.25, 0.03);
        level.sendParticles(ParticleTypes.CLOUD, center.x, center.y, center.z, 8, 0.2, 0.2, 0.2, 0.05);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.SOUL_ESCAPE, SoundSource.BLOCKS, 1.0F, 0.8F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6F, 0.9F);
    }

    /** Reads every item back, upgrading ones saved by an older game version. Null if any of them can't be read. */
    private static List<ItemStack> readItems(MinecraftServer server, Grave grave) {
        RegistryOps<Tag> ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        int currentVersion = SharedConstants.getCurrentVersion().dataVersion().version();
        List<ItemStack> stacks = new ArrayList<>(grave.items().size());
        for (Grave.StoredItem stored : grave.items()) {
            Tag tag = stored.item();
            if (grave.dataVersion() < currentVersion) {
                tag = server.getFixerUpper().update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, tag),
                        grave.dataVersion(), currentVersion).getValue();
            }
            var read = ItemStack.CODEC.parse(ops, tag);
            if (read.result().isEmpty()) {
                LOGGER.error("Grave {} of {} at {} {} holds an item that can't be read: {} ({})", grave.id(), grave.ownerName(),
                        grave.dimension(), grave.pos().toShortString(), stored.item(), read.error().map(error -> error.message()).orElse(""));
                UNREADABLE.add(grave.id());
                return null;
            }
            stacks.add(read.result().get());
        }
        return stacks;
    }

    /** Takes the grave out of the saved data, then clears its block. False if someone else got there first. */
    private static boolean remove(MinecraftServer server, Grave grave) {
        if (!data(server).remove(grave)) {
            return false;
        }
        GraveDisplays.forget(server, grave);
        ServerLevel level = level(server, grave);
        if (level != null) {
            BlockState current = level.getBlockState(grave.pos());
            if (GraveBlocks.hasGraveShape(current)) {
                BlockState left = GraveBlocks.waterlogged(current) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
                setGraveBlock(level, grave.pos(), left);
            }
        }
        return true;
    }

    private static boolean setGraveBlock(ServerLevel level, BlockPos pos, BlockState state) {
        changingBlocks = true;
        try {
            return level.setBlock(pos, state, Block.UPDATE_ALL);
        } finally {
            changingBlocks = false;
        }
    }

    // ---- every second -------------------------------------------------------------------------------

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0 || server.overworld() == null) {
            return;
        }
        GraveData data = data(server);
        ServerConfig config = ServerConfig.get();
        if (!data.isEmpty() && config.graveDespawn && server.tickRateManager().runsNormally()) {
            for (Grave grave : data.all()) {
                long age = Math.min(grave.age() + 20, config.graveDespawnTicks);
                ServerLevel level = level(server, grave);
                // A grave whose time is up drops its contents once someone is near enough for its chunk to run.
                if (age >= config.graveDespawnTicks && level != null && level.isPositionEntityTicking(grave.pos())
                        && !UNREADABLE.contains(grave.id())) {
                    dropContents(server, grave);
                } else if (age != grave.age()) {
                    data.put(grave.withAge(age));
                }
            }
        }
        GraveDisplays.refresh(server, data);
    }

    public static void forgetPlayer(ServerPlayer player) {
        LAST_TAKEN.remove(player.getUUID());
        GraveDisplays.forgetPlayer(player);
    }

    // ---- messages -----------------------------------------------------------------------------------

    static Component message(String key, String fallback, Object... arguments) {
        return Component.translatableWithFallback("vanilla_plus_features.grave." + key, fallback, arguments)
                .withStyle(ChatFormatting.GRAY);
    }

    static MutableComponent coordinates(BlockPos pos) {
        return Component.literal(pos.getX() + " " + pos.getY() + " " + pos.getZ()).withStyle(ChatFormatting.GREEN);
    }

    static Component dimensionName(Identifier dimension) {
        return switch (dimension.toString()) {
            case "minecraft:overworld" -> Component.translatableWithFallback("vanilla_plus_features.grave.overworld", "the Overworld");
            case "minecraft:the_nether" -> Component.translatableWithFallback("vanilla_plus_features.grave.the_nether", "the Nether");
            case "minecraft:the_end" -> Component.translatableWithFallback("vanilla_plus_features.grave.the_end", "the End");
            default -> Component.literal(dimension.toString());
        };
    }
}
