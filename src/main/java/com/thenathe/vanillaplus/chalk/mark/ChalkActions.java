package com.thenathe.vanillaplus.chalk.mark;

import com.thenathe.vanillaplus.chalk.item.ChalkVariant;
import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Drawing with chalk and rubbing marks out. Runs on the server only. */
public final class ChalkActions {
    private ChalkActions() {
    }

    /**
     * Using chalk on a block. Called where vanilla would call the item's own use, so blocks with their
     * own right-click action (chests, doors) still get it first unless the player is sneaking.
     */
    public static InteractionResult draw(UseOnContext context, ChalkVariant variant) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        BlockPos support = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockPos space = support.relative(face);

        if (!canSupport(level, support, face) || !isOpen(level.getBlockState(space))) {
            return InteractionResult.PASS;
        }
        if (player != null && (!level.mayInteract(player, space) || !player.mayUseItemAt(space, face, stack))) {
            return InteractionResult.FAIL;
        }

        int region = MarkGeometry.regionAt(context.getClickLocation(), support, face);
        Marks.put(level, new Mark(space, face, variant, region, false));

        RandomSource random = level.getRandom();
        if (player != null && !player.hasInfiniteMaterials() && stack.getDamageValue() + 1 >= stack.getMaxDamage()) {
            level.playSound(null, space, SoundEvents.GRAVEL.breakSound().orElseThrow().value(), SoundSource.BLOCKS,
                    0.5f, 1.0f);
        }
        if (player != null) {
            stack.hurtAndBreak(1, player, context.getHand());
        }
        level.playSound(null, space, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.6f,
                random.nextFloat() * 0.2f + 0.8f);
        if (ServerConfig.get().chalkParticles) {
            Vec3 center = faceCenter(space, face);
            level.sendParticles(ParticleTypes.POOF, center.x, center.y, center.z, 1, 0.15, 0.05, 0.15, 0.005);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    /**
     * Punching a face that holds a mark rubs the mark out instead of mining. Returns PASS when there's
     * no mark there or the player may not change the world at that spot, so vanilla handles the punch.
     */
    public static InteractionResult attack(Player player, Level world, InteractionHand hand, BlockPos support, Direction face) {
        if (!(world instanceof ServerLevel level) || !(player instanceof ServerPlayer serverPlayer) || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        BlockPos space = support.relative(face);
        Mark mark = Marks.find(level, space, face).orElse(null);
        if (mark == null || !mayErase(serverPlayer, level, support, space)) {
            return InteractionResult.PASS;
        }
        erase(level, mark);
        return InteractionResult.SUCCESS;
    }

    /** Sneaking and using an empty main hand on a mark's face also rubs it out; handy in creative. */
    public static InteractionResult useEmptyHand(Player player, Level world, InteractionHand hand, BlockHitResult hit) {
        if (!(world instanceof ServerLevel level) || !(player instanceof ServerPlayer serverPlayer)
                || hand != InteractionHand.MAIN_HAND || !player.isSecondaryUseActive()
                || !player.getMainHandItem().isEmpty() || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        BlockPos support = hit.getBlockPos();
        Direction face = hit.getDirection();
        BlockPos space = support.relative(face);
        Mark mark = Marks.find(level, space, face).orElse(null);
        if (mark == null || !mayErase(serverPlayer, level, support, space)) {
            return InteractionResult.PASS;
        }
        erase(level, mark);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** The same checks vanilla makes before a block can be mined. */
    private static boolean mayErase(ServerPlayer player, ServerLevel level, BlockPos support, BlockPos space) {
        if (level.getServer().isUnderSpawnProtection(level, support, player)) {
            return false;
        }
        if (!level.mayInteract(player, support) || !level.mayInteract(player, space)) {
            return false;
        }
        return !player.blockActionRestricted(level, support, player.gameMode());
    }

    private static void erase(ServerLevel level, Mark mark) {
        Marks.remove(level, mark);
        RandomSource random = level.getRandom();
        level.playSound(null, mark.space(), SoundEvents.WART_BLOCK.hitSound().orElseThrow().value(), SoundSource.BLOCKS, 0.5f,
                random.nextFloat() * 0.2f + 0.8f);
        if (ServerConfig.get().chalkParticles) {
            Vec3 center = faceCenter(mark.space(), mark.face());
            DustParticleOptions dust = new DustParticleOptions(mark.variant().rgb(), 1.0f);
            double spreadX = mark.face().getAxis() == Direction.Axis.X ? 0.02 : 0.25;
            double spreadY = mark.face().getAxis() == Direction.Axis.Y ? 0.02 : 0.25;
            double spreadZ = mark.face().getAxis() == Direction.Axis.Z ? 0.02 : 0.25;
            level.sendParticles(dust, center.x, center.y, center.z, 8, spreadX, spreadY, spreadZ, 0.0);
            level.sendParticles(ParticleTypes.CLOUD, center.x, center.y, center.z, 1, 0.1, 0.02, 0.1, 0.0);
        }
    }

    /** Whether a face can hold a mark: Chalk asks for a full face, judged by the block's collision shape. */
    public static boolean canSupport(Level level, BlockPos support, Direction face) {
        BlockState state = level.getBlockState(support);
        if (state.is(Blocks.MOVING_PISTON)) {
            return false;
        }
        return Block.isFaceFull(state.getCollisionShape(level, support), face);
    }

    /** A new mark needs an empty space: air, or a light block (perhaps another glow mark's). */
    private static boolean isOpen(BlockState state) {
        return state.isAir() || state.is(Blocks.LIGHT);
    }

    /** A point just off the supporting face, in the middle of the mark. */
    private static Vec3 faceCenter(BlockPos space, Direction face) {
        Vec3 center = Vec3.atCenterOf(space);
        return center.subtract(face.getStepX() * 0.45, face.getStepY() * 0.45, face.getStepZ() * 0.45);
    }
}
