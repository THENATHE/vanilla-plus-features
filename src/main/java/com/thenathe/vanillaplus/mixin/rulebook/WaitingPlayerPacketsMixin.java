package com.thenathe.vanillaplus.mixin.rulebook;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.thenathe.vanillaplus.rulebook.RuleBook;
import com.thenathe.vanillaplus.rulebook.RuleBookMenu;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseBox;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Refuses what a player who still has to answer the rule book tries to do. Each handler first moves its packet to the
 * server thread, so the checks come right after that call.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class WaitingPlayerPacketsMixin {
    @Unique
    private static final String ON_SERVER_THREAD = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V";
    /** Smaller differences than this are the client settling onto the ground. */
    @Unique
    private static final double HELD_DISTANCE_SQUARED = 1.0E-3;

    @Shadow public ServerPlayer player;

    @Shadow
    public abstract void teleport(double x, double y, double z, float yRot, float xRot);

    @Shadow
    public abstract void ackBlockChangesUpTo(int packetSequenceNr);

    // ---- staying in place ---------------------------------------------------------------------------

    /** Looking around is fine; a position that moved is answered with the one the player is held at. */
    @Inject(method = "handlePlayerPositionChange", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$holdStill(double x, double y, double z, float yRot, float xRot, boolean onGround, boolean horizontalCollision,
                                       CallbackInfo callback) {
        if (!RuleBook.holdsStill(player)) {
            return;
        }
        callback.cancel();
        if (!player.isPassenger() && player.position().distanceToSqr(new Vec3(x, y, z)) > HELD_DISTANCE_SQUARED) {
            teleport(player.getX(), player.getY(), player.getZ(), yRot, xRot);
        } else {
            player.absSnapRotationTo(yRot, xRot);
        }
    }

    @Inject(method = "handleMoveVehicle", at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void vanillaPlus$holdVehicle(CallbackInfo callback) {
        if (RuleBook.holdsStill(player)) {
            callback.cancel();
            if (player.isPassenger()) {
                player.connection.send(ClientboundMoveVehiclePacket.fromEntity(player.getRootVehicle()));
            }
        }
    }

    /** Without the keys the player neither crouches nor climbs off what they ride. */
    @Inject(method = "handlePlayerInput", at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void vanillaPlus$ignoreKeys(ServerboundPlayerInputPacket packet, CallbackInfo callback) {
        if (!packet.input().equals(Input.EMPTY)) {
            RuleBook.noticeInput(player);
        }
        if (RuleBook.holdsStill(player)) {
            callback.cancel();
            player.setLastClientInput(Input.EMPTY);
            player.setShiftKeyDown(false);
        }
    }

    @Inject(method = "handlePlayerCommand", at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void vanillaPlus$refusePlayerCommand(ServerboundPlayerCommandPacket packet, CallbackInfo callback) {
        boolean refused = switch (packet.getAction()) {
            case START_RIDING_JUMP, START_FALL_FLYING -> RuleBook.holdsStill(player);
            case OPEN_INVENTORY -> RuleBook.blocksActions(player);
            default -> false;
        };
        if (refused) {
            callback.cancel();
        }
    }

    // ---- doing nothing --------------------------------------------------------------------------------

    @Inject(method = "handlePlayerAction", at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void vanillaPlus$refuseAction(ServerboundPlayerActionPacket packet, CallbackInfo callback) {
        vanillaPlus$refuseBlockChange(packet.getSequence(), callback);
    }

    @Inject(method = "handleUseItemOn", at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void vanillaPlus$refuseUseOn(ServerboundUseItemOnPacket packet, CallbackInfo callback) {
        vanillaPlus$refuseBlockChange(packet.sequence(), callback);
    }

    @Inject(method = "handleUseItem", at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void vanillaPlus$refuseUse(ServerboundUseItemPacket packet, CallbackInfo callback) {
        vanillaPlus$refuseBlockChange(packet.sequence(), callback);
    }

    /** Answering the sequence number makes the client put back the blocks it already changed on its side. */
    @Unique
    private void vanillaPlus$refuseBlockChange(int sequence, CallbackInfo callback) {
        if (RuleBook.blocksActions(player)) {
            callback.cancel();
            ackBlockChangesUpTo(sequence);
            RuleBook.refuseAction(player);
        }
    }

    @Inject(method = {"handleAttack", "handleInteract", "handleSpectatorAction", "handleTeleportToEntityPacket", "handlePickItemFromBlock",
            "handlePickItemFromEntity", "handleBundleItemSelectedPacket", "handleContainerClick", "handlePlaceRecipe", "handleSetCreativeModeSlot"},
            at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void vanillaPlus$refuse(CallbackInfo callback) {
        if (RuleBook.blocksActions(player)) {
            callback.cancel();
            RuleBook.refuseAction(player);
        }
    }

    /** Turning the rule book's pages is a button click too. */
    @Inject(method = "handleContainerButtonClick", at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void vanillaPlus$onlyTurnPages(CallbackInfo callback) {
        if (RuleBook.blocksActions(player) && !(player.containerMenu instanceof RuleBookMenu)) {
            callback.cancel();
        }
    }

    /** These run on the server thread once the text has been filtered. */
    @Inject(method = {"updateBookContents", "signBook", "updateSignText"}, at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$writeNothing(CallbackInfo callback) {
        if (RuleBook.blocksActions(player)) {
            callback.cancel();
            RuleBook.refuseAction(player);
        }
    }

    /** Only the last step is skipped: a signed command left unread would break the player's chat afterwards. */
    @WrapWithCondition(method = {"performUnsignedChatCommand", "performSignedChatCommand"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/commands/Commands;performCommand(Lnet/minecraft/commands/CommandSourceStack;Lnet/minecraft/commands/ParseBox$Result;Ljava/lang/String;)V"))
    private boolean vanillaPlus$onlyAnswerCommands(CommandSourceStack source, ParseBox.Result parsed, String command) {
        return RuleBook.allowsCommand(player, command);
    }
}
