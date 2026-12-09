package com.thenathe.vanillaplus.chalk;

import com.thenathe.vanillaplus.chalk.command.ChalkCommand;
import com.thenathe.vanillaplus.chalk.item.ChalkConversionRecipe;
import com.thenathe.vanillaplus.chalk.legacy.LegacyChunkUpgrade;
import com.thenathe.vanillaplus.chalk.legacy.LegacyItemUpgrade;
import com.thenathe.vanillaplus.chalk.mark.ChalkActions;
import com.thenathe.vanillaplus.chalk.mark.MarkCleanup;
import com.thenathe.vanillaplus.chalk.mark.MarkDisplays;
import com.thenathe.vanillaplus.chalk.mark.Marks;
import com.thenathe.vanillaplus.config.FeatureSwitches;
import com.thenathe.vanillaplus.config.ServerConfig;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Chalk marks, merged from Vanilla Chalk. Chalk is a vanilla item with data components and marks are shown with
 * packet-only display entities, so players need only the resource pack.
 *
 * <p>Everything chalk stores keeps Vanilla Chalk's {@code vanilla_chalk} namespace: the item models and the
 * {@code vanilla_chalk} entry in an item's custom data, the recipes, and the {@code vanilla_chalk:marks} chunk
 * attachment. Worlds and items from the standalone mod load unchanged.
 *
 * <p>With the switch off, chalk does nothing and players see no marks, recipes or {@code /chalk} command. Marks
 * stay saved with their chunks and chalk items stay as they are; both come back when it is switched on.
 */
public final class Chalk {
    public static final String NAMESPACE = "vanilla_chalk";
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");

    private Chalk() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(NAMESPACE, path);
    }

    public static boolean enabled() {
        return ServerConfig.get().chalk;
    }

    public static void initialize() {
        Marks.initialize();
        // Recipe serializers aren't synced to clients, so this adds nothing a vanilla client must know.
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id("chalk_conversion"), ChalkConversionRecipe.SERIALIZER);
        FeatureSwitches.register("chalk", config -> config.chalk, Chalk::switched);

        AttackBlockCallback.EVENT.register((player, level, hand, pos, face) ->
                enabled() ? ChalkActions.attack(player, level, hand, pos, face) : InteractionResult.PASS);
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
                enabled() ? ChalkActions.useEmptyHand(player, level, hand, hit) : InteractionResult.PASS);
        CommandRegistrationCallback.EVENT.register(ChalkCommand::register);
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (enabled()) {
                MarkCleanup.endOfTick(level);
            }
        });
        // Blocks may have changed while chalk was off, so a chunk's marks are looked at again as it loads.
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
            if (enabled()) {
                MarkCleanup.recheckChunk(level, chunk);
            }
        });
        ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> MarkDisplays.chunkUnloaded(level, chunk.getPos()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            MarkDisplays.clear();
            MarkCleanup.clear();
            int marks = LegacyChunkUpgrade.convertedMarks();
            int items = LegacyItemUpgrade.convertedItems();
            if (marks > 0 || items > 0) {
                LOGGER.info("Converted {} original Chalk mark(s) and {} item stack(s) since start", marks, items);
            }
        });
    }

    /**
     * Shows or hides every mark players can see, and reloads the data packs so the chalk recipes come or go with
     * the switch.
     */
    private static void switched(MinecraftServer server, boolean on) {
        if (on) {
            MarkDisplays.showAll(server);
        } else {
            MarkDisplays.hideAll(server);
            MarkCleanup.clear();
        }
        // The recipes follow the switch through the feature_enabled condition: FeatureSwitches reloads the data.
    }
}
