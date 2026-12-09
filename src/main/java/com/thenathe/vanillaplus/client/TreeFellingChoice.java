package com.thenathe.vanillaplus.client;

import com.thenathe.vanillaplus.client.settings.Setting;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.trees.FellingPayloads;
import com.thenathe.vanillaplus.trees.FellingTrigger;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * This player's tree felling trigger on the connected server, for the settings screen. The server keeps the choice;
 * this only shows it and sends a new one when the screen is saved.
 */
public final class TreeFellingChoice {
    private static final List<FellingTrigger> TRIGGERS = List.of(FellingTrigger.values());

    /** The player's own trigger as the server last sent it: empty when they haven't picked one, null before it's known. */
    private static @Nullable String chosen;
    private static @Nullable FellingTrigger edited;

    private TreeFellingChoice() {
    }

    static void received(String trigger) {
        chosen = trigger;
    }

    static void reset() {
        chosen = null;
        edited = null;
    }

    /** The settings row, or null when the server doesn't offer tree felling. */
    static @Nullable Setting row() {
        ServerConfig server = ClientState.serverSettings();
        if (chosen == null || server == null || !server.treeFelling) {
            return null;
        }
        FellingTrigger serverDefault = FellingTrigger.byId(server.treeFellingDefaultTrigger, FellingTrigger.UNLESS_CROUCHING);
        edited = FellingTrigger.byId(chosen, serverDefault);
        List<Component> names = TRIGGERS.stream()
                .<Component>map(trigger -> Component.translatable("vanilla_plus_features.tree_felling.choice." + trigger.id())).toList();
        return Setting.choice("tree_felling_trigger", TRIGGERS.indexOf(serverDefault), names,
                () -> TRIGGERS.indexOf(edited), index -> edited = TRIGGERS.get(index));
    }

    /** Sends the trigger picked in the settings screen, if it changed. */
    static void save() {
        if (edited == null || chosen == null || edited.id().equals(chosen)
                || !ClientPlayNetworking.canSend(FellingPayloads.Choose.TYPE)) {
            return;
        }
        ServerConfig server = ClientState.serverSettings();
        boolean followsDefault = chosen.isEmpty() && server != null
                && edited == FellingTrigger.byId(server.treeFellingDefaultTrigger, FellingTrigger.UNLESS_CROUCHING);
        if (!followsDefault) {
            ClientPlayNetworking.send(new FellingPayloads.Choose(edited.id()));
        }
    }
}
