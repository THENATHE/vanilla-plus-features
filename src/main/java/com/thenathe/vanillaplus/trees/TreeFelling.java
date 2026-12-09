package com.thenathe.vanillaplus.trees;

import com.mojang.serialization.Codec;
import com.thenathe.vanillaplus.VanillaPlusFeatures;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockItemTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/**
 * Tree felling: chopping one log of a tree with an axe brings the rest of the tree down. Each player picks when that
 * happens ({@link FellingTrigger}); the server setting is the choice of players who haven't picked one.
 *
 * <p>A tree has to look like one ({@link TreeShape}): logs a player placed, or blocks that don't belong beside a
 * tree, leave it standing, and so does a lack of natural leaves. Every log is checked with
 * {@link FellingProtection} first, then broken through the player's normal break path from the top down, so tool wear,
 * statistics, drops and break events all happen as if the player had chopped each one.
 */
public final class TreeFelling {
    public static final TagKey<Block> FELLABLE_LOGS = blockTag("fellable_logs");
    public static final TagKey<Block> TREE_NEIGHBOURS = blockTag("tree_neighbours");
    public static final TagKey<Block> NETHER_CANOPY = blockTag("nether_canopy");

    /** The player's own trigger, saved with the player and kept through death. */
    public static final AttachmentType<String> TRIGGER = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(VanillaPlusFeatures.MOD_ID, "tree_felling_trigger"),
            builder -> builder.persistent(Codec.STRING).copyOnDeath());

    public static final Identifier SLOWDOWN_MODIFIER = Identifier.fromNamespaceAndPath(VanillaPlusFeatures.MOD_ID, "tree_felling_slowdown");
    /** The most wart blocks and shroomlights brought down with a huge fungus. */
    public static final int MAX_CANOPY_BLOCKS = 512;
    /** How often the size of the tree a player is looking at is measured again while they keep looking at it. */
    private static final int MEASURE_INTERVAL_TICKS = 20;

    /** Players whose tree is coming down right now; the breaks of its logs must not fell anything again. */
    private static final Set<UUID> FELLING = new HashSet<>();
    /** The tree each player with an axe is looking at, and how many logs fall with it. */
    private static final Map<UUID, MeasuredTree> LOOKED_AT = new HashMap<>();
    /** While a tree comes down with the drops-at-stump setting on, everything it drops lands here. */
    private static @Nullable BlockPos stump;

    private record MeasuredTree(BlockPos pos, long measuredAt, int logs) {
    }

    private TreeFelling() {
    }

    public static void initialize() {
        PlacedLogs.initialize();
        PayloadTypeRegistry.clientboundPlay().register(FellingPayloads.Choice.TYPE, FellingPayloads.Choice.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(FellingPayloads.Choose.TYPE, FellingPayloads.Choose.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(FellingPayloads.Choose.TYPE, (payload, context) -> {
            FellingTrigger trigger = FellingTrigger.byId(payload.trigger(), null);
            if (trigger != null) {
                choose(context.player(), trigger);
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sendChoice(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LOOKED_AT.remove(handler.player.getUUID()));
        PlayerBlockBreakEvents.AFTER.register(TreeFelling::afterBreak);
    }

    public static FellingTrigger triggerOf(ServerPlayer player) {
        FellingTrigger fallback = defaultTrigger();
        String chosen = player.getAttached(TRIGGER);
        return chosen == null ? fallback : FellingTrigger.byId(chosen, fallback);
    }

    public static FellingTrigger defaultTrigger() {
        return FellingTrigger.byId(ServerConfig.get().treeFellingDefaultTrigger, FellingTrigger.UNLESS_CROUCHING);
    }

    public static void choose(ServerPlayer player, FellingTrigger trigger) {
        player.setAttached(TRIGGER, trigger.id());
        sendChoice(player);
    }

    public static void sendChoice(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, FellingPayloads.Choice.TYPE)) {
            String chosen = player.getAttached(TRIGGER);
            ServerPlayNetworking.send(player, new FellingPayloads.Choice(chosen == null ? "" : chosen));
        }
    }

    /** Where a dropped item should land: the stump while a tree comes down, otherwise where it dropped. */
    public static BlockPos dropPosition(BlockPos pos) {
        return stump == null ? pos : stump;
    }

    /** Slows the chopping of a tree's log by the size of the tree that would come down. */
    public static void tick(MinecraftServer server) {
        ServerConfig config = ServerConfig.get();
        boolean slowing = config.treeFelling && config.treeFellingSlowdown;
        if (!slowing && LOOKED_AT.isEmpty()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            updateSlowdown(player, slowing);
        }
    }

    public static void serverStopped() {
        FELLING.clear();
        LOOKED_AT.clear();
        stump = null;
    }

    private static void afterBreak(Level level, Player player, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity) {
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        boolean placed = PlacedLogs.isPlaced(serverLevel, pos);
        PlacedLogs.broken(serverLevel, pos);
        if (placed || FELLING.contains(player.getUUID()) || !fellsWith(serverPlayer, state)) {
            return;
        }
        fell(serverPlayer, serverLevel, pos, state);
    }

    /** Whether this player chopping this log, as they are now, brings its tree down. */
    private static boolean fellsWith(ServerPlayer player, BlockState log) {
        ServerConfig config = ServerConfig.get();
        if (!config.treeFelling || player.isCreative() || player.isSpectator()) {
            return false;
        }
        if (!log.is(FELLABLE_LOGS) || !config.treeFellingNetherFungi && isStem(log)) {
            return false;
        }
        return player.getMainHandItem().is(ItemTags.AXES) && triggerOf(player).fells(player.isShiftKeyDown());
    }

    private static void fell(ServerPlayer player, ServerLevel level, BlockPos cut, BlockState log) {
        ServerConfig config = ServerConfig.get();
        TreeShape.Result tree = TreeShape.find(terrain(level, log), position(cut), false,
                config.treeFellingMaxLogs, config.treeFellingMinLeaves, MAX_CANOPY_BLOCKS);
        if (tree.verdict() == TreeShape.Verdict.TOO_BIG) {
            player.sendOverlayMessage(message("too_big", "This tree is too big to fell in one go."));
        }
        if (!tree.fells()) {
            return;
        }
        ItemStack axe = player.getMainHandItem();
        if (!axeLasts(axe, tree.logs().size())) {
            player.sendOverlayMessage(message("worn_axe", "Your axe is too worn to fell this tree."));
            return;
        }
        List<BlockPos> logs = blockPositions(tree.logs());
        List<BlockPos> canopy = blockPositions(tree.canopy());
        for (BlockPos pos : logs) {
            if (!FellingProtection.mayBreak(player, level, pos, level.getBlockState(pos))) {
                return;
            }
        }
        for (BlockPos pos : canopy) {
            if (!FellingProtection.mayBreak(player, level, pos, level.getBlockState(pos))) {
                return;
            }
        }

        FELLING.add(player.getUUID());
        stump = config.treeFellingDropsAtStump ? cut.immutable() : null;
        try {
            for (BlockPos pos : logs) {
                if (axe.isEmpty() || player.getMainHandItem() != axe) {
                    break;
                }
                if (level.getBlockState(pos).is(log.getBlock())) {
                    player.gameMode.destroyBlock(pos);
                }
            }
            for (BlockPos pos : canopy) {
                level.destroyBlock(pos, true, player);
            }
        } finally {
            FELLING.remove(player.getUUID());
            stump = null;
        }
        List<BlockPos> felled = new ArrayList<>(logs);
        felled.add(cut);
        BoundingBox.encapsulatingPositions(felled).ifPresent(area -> FastLeafDecay.felledCanopy(level, area));
    }

    /** Whether the axe survives chopping every log; a nearly broken axe chops only the one log. */
    private static boolean axeLasts(ItemStack axe, int logs) {
        if (!axe.isDamageableItem()) {
            return true;
        }
        Tool tool = axe.get(DataComponents.TOOL);
        int damagePerLog = tool == null ? 0 : tool.damagePerBlock();
        return axe.getMaxDamage() - axe.getDamageValue() > logs * damagePerLog;
    }

    private static void updateSlowdown(ServerPlayer player, boolean slowing) {
        int logs = slowing ? lookedAtTreeSize(player) : 0;
        AttributeInstance speed = player.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        if (speed == null) {
            return;
        }
        if (logs <= 1) {
            if (speed.getModifier(SLOWDOWN_MODIFIER) != null) {
                speed.removeModifier(SLOWDOWN_MODIFIER);
            }
            if (logs == 0) {
                LOOKED_AT.remove(player.getUUID());
            }
            return;
        }
        double amount = 1 / TreeShape.chopSlowdown(logs, ServerConfig.get().treeFellingMaxSlowdown) - 1;
        AttributeModifier current = speed.getModifier(SLOWDOWN_MODIFIER);
        if (current == null || current.amount() != amount) {
            speed.addOrUpdateTransientModifier(new AttributeModifier(SLOWDOWN_MODIFIER, amount,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /**
     * How many logs would fall if this player chopped the log they're looking at now, or 0 when chopping it wouldn't
     * fell anything. The block break speed is set before the player starts chopping, so the client and the server
     * agree on how long the log takes.
     */
    private static int lookedAtTreeSize(ServerPlayer player) {
        if (!player.getMainHandItem().is(ItemTags.AXES) || player.isCreative() || player.isSpectator()
                || !triggerOf(player).fells(player.isShiftKeyDown())) {
            return 0;
        }
        HitResult hit = player.pick(player.blockInteractionRange(), 1.0F, false);
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            return 0;
        }
        ServerLevel level = player.level();
        BlockPos pos = blockHit.getBlockPos();
        BlockState log = level.getBlockState(pos);
        if (!fellsWith(player, log)) {
            return 0;
        }
        MeasuredTree measured = LOOKED_AT.get(player.getUUID());
        long now = level.getGameTime();
        if (measured != null && measured.pos().equals(pos) && now - measured.measuredAt() < MEASURE_INTERVAL_TICKS) {
            return measured.logs();
        }
        int logs = 1;
        if (!PlacedLogs.isPlaced(level, pos)) {
            ServerConfig config = ServerConfig.get();
            TreeShape.Result tree = TreeShape.find(terrain(level, log), position(pos), true,
                    config.treeFellingMaxLogs, config.treeFellingMinLeaves, 0);
            logs = tree.fells() ? tree.logs().size() : 1;
        }
        LOOKED_AT.put(player.getUUID(), new MeasuredTree(pos.immutable(), now, logs));
        return logs;
    }

    private static TreeShape.Terrain terrain(ServerLevel level, BlockState treeLog) {
        Block treeBlock = treeLog.getBlock();
        boolean nether = isStem(treeLog);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        return (x, y, z) -> {
            cursor.set(x, y, z);
            if (!level.isLoaded(cursor)) {
                // Never fell into ground that isn't loaded.
                return TreeShape.Kind.FOREIGN;
            }
            return kindOf(level, cursor, level.getBlockState(cursor), treeBlock, nether);
        };
    }

    private static TreeShape.Kind kindOf(ServerLevel level, BlockPos pos, BlockState state, Block treeBlock, boolean nether) {
        if (state.isAir()) {
            return TreeShape.Kind.ALLOWED;
        }
        if (state.is(BlockTags.LOGS)) {
            if (PlacedLogs.isPlaced(level, pos)) {
                return TreeShape.Kind.PLACED_LOG;
            }
            return state.is(treeBlock) ? TreeShape.Kind.TREE_LOG : TreeShape.Kind.OTHER_LOG;
        }
        if (state.getBlock() instanceof LeavesBlock) {
            return state.getValue(LeavesBlock.PERSISTENT) ? TreeShape.Kind.PLACED_LEAVES : TreeShape.Kind.NATURAL_LEAVES;
        }
        if (nether && state.is(NETHER_CANOPY)) {
            return TreeShape.Kind.CANOPY;
        }
        return state.is(TREE_NEIGHBOURS) ? TreeShape.Kind.ALLOWED : TreeShape.Kind.FOREIGN;
    }

    private static boolean isStem(BlockState log) {
        return log.is(BlockItemTags.CRIMSON_STEMS.block()) || log.is(BlockItemTags.WARPED_STEMS.block());
    }

    private static TreeShape.Pos position(BlockPos pos) {
        return new TreeShape.Pos(pos.getX(), pos.getY(), pos.getZ());
    }

    private static List<BlockPos> blockPositions(List<TreeShape.Pos> positions) {
        return positions.stream().map(pos -> new BlockPos(pos.x(), pos.y(), pos.z())).toList();
    }

    public static Component message(String key, String fallback) {
        return Component.translatableWithFallback("vanilla_plus_features.tree_felling." + key, fallback);
    }

    private static TagKey<Block> blockTag(String path) {
        return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(VanillaPlusFeatures.MOD_ID, path));
    }
}
