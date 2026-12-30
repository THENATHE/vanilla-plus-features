package com.thenathe.vanillaplus;

import com.thenathe.vanillaplus.catchup.CatchUp;
import com.thenathe.vanillaplus.chalk.Chalk;
import com.thenathe.vanillaplus.config.FeatureSwitches;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.config.SettingsCondition;
import com.thenathe.vanillaplus.features.ArmoredElytra;
import com.thenathe.vanillaplus.features.ArmoredElytraImport;
import com.thenathe.vanillaplus.features.EnderChestDrops;
import com.thenathe.vanillaplus.features.NetheriteInstamine;
import com.thenathe.vanillaplus.features.StructurePlacement;
import com.thenathe.vanillaplus.features.TemperTakeover;
import com.thenathe.vanillaplus.features.TurtleShellBox;
import com.thenathe.vanillaplus.graves.GraveCommands;
import com.thenathe.vanillaplus.graves.Graves;
import com.thenathe.vanillaplus.leaves.RideThroughLeaves;
import com.thenathe.vanillaplus.mobcounts.MobCounts;
import com.thenathe.vanillaplus.mobs.HarderMobs;
import com.thenathe.vanillaplus.network.ServerNetworking;
import com.thenathe.vanillaplus.outposts.ClearableOutposts;
import com.thenathe.vanillaplus.petcare.HealthierPets;
import com.thenathe.vanillaplus.petcare.PetCollars;
import com.thenathe.vanillaplus.pets.PetFeatures;
import com.thenathe.vanillaplus.portable.PortableOpening;
import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import com.thenathe.vanillaplus.rulebook.RuleBook;
import com.thenathe.vanillaplus.trees.FastLeafDecay;
import com.thenathe.vanillaplus.trees.FellingCommand;
import com.thenathe.vanillaplus.trees.TreeFelling;
import com.thenathe.vanillaplus.villagerinventory.VillagerInventories;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class VanillaPlusFeatures implements ModInitializer {
    public static final String MOD_ID = "vanilla_plus_features";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ServerConfig.get();
        FeatureSwitches.initialize();
        ServerNetworking.initialize();
        EnderChestDrops.initialize();
        TurtleShellBox.initialize();
        PetFeatures.initialize();
        ArmoredElytraImport.initialize();
        TemperTakeover.initialize();
        SettingsCondition.register();
        TreeFelling.initialize();
        VillagerInventories.initialize();
        MobCounts.initialize();
        ClearableOutposts.initialize();
        HarderMobs.initialize();
        PetCollars.initialize();
        HealthierPets.initialize();
        RideThroughLeaves.initialize();
        CatchUp.initialize();
        RuleBook.initialize();
        ServerLifecycleEvents.SERVER_STARTING.register(ArmoredElytra::serverStarting);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            ArmoredElytra.serverStopped(server);
            Graves.serverStopped();
            FastLeafDecay.serverStopped();
            TreeFelling.serverStopped();
            int imported = ArmoredElytraImport.takeConvertedCount();
            if (imported > 0) {
                LOGGER.info("Converted {} Armored Elytra items to armored chestplates while this server ran.", imported);
            }
        });

        // Graves come first: nothing else should act on a click aimed at a grave.
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> Graves.use(player, level, hand, hit.getBlockPos()));
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> Graves.attack(player, level, pos));
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> Graves.beforeBreak(level, player, pos));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> Graves.forgetPlayer(newPlayer));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> Graves.forgetPlayer(handler.player));

        UseBlockCallback.EVENT.register(StructurePlacement::use);
        PlayerBlockBreakEvents.AFTER.register(StructurePlacement::dismantle);
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (player instanceof ServerPlayer serverPlayer && !player.isSpectator()
                    && PortableOpening.openFromHand(serverPlayer, hand)) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                NetheriteInstamine.update(player);
            }
            ArmoredElytra.tick(server);
            Graves.tick(server);
            FastLeafDecay.tick(server);
            TreeFelling.tick(server);
            PortableOpening.endOfTick(server);
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(PortableOpening::closeAll);

        // An opened box also closes through its menu's validity check; these close it at once.
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer player) {
                PortableOpening.closeNow(player);
            }
        });
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
            PortableOpening.closeNow(player);
            Graves.forgetPlayer(player);
        });

        // Merged from Vanilla Chalk and Vanilla Friendly Protection and Shop; each has its own switches.
        Chalk.initialize();
        ProtectionAndShops.initialize();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(Commands.literal("shulker").executes(context -> {
                ServerPlayer player = context.getSource().getPlayerOrException();
                PortableOpening.Result result = PortableOpening.openHeld(player);
                if (result.status() != PortableOpening.OPENED) {
                    context.getSource().sendFailure(result.message());
                    return 0;
                }
                return 1;
            }));
            GraveCommands.register(dispatcher);
            FellingCommand.register(dispatcher);
        });

        LOGGER.info("Vanilla+ Features is ready.");
    }
}
