package com.thenathe.vanillaplus.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.permission.v1.PermissionContextOwner;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What a feature needs beyond reading its switch from {@link ServerConfig#get()}: being told when its switch
 * flips, commands that only exist while it is on, and data pack files that only load while it is on.
 *
 * <p>Most features need none of this and just check their switch where they act. A feature that keeps
 * something going between ticks (chalk marks shown to players, the protection database) registers its switch
 * here so it can start or stop cleanly when an operator changes the settings.
 */
public final class FeatureSwitches {
    /** Reads one switch from a settings object. */
    public interface Switch {
        boolean isOn(ServerConfig config);
    }

    /** Called on the server thread after the live settings were replaced. */
    public interface Listener {
        void settingsChanged(MinecraftServer server, ServerConfig before, ServerConfig after);
    }

    /** Called on the server thread when a registered switch flipped. */
    public interface Flip {
        void switched(MinecraftServer server, boolean on);
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    private static final Map<String, Switch> SWITCHES = new LinkedHashMap<>();
    private static final List<Listener> LISTENERS = new ArrayList<>();
    /**
     * Every setting a data pack condition read while the data last loaded, by a name that tells the conditions
     * apart. Data loads on worker threads, hence the concurrent map.
     */
    private static final Map<String, Switch> READ_BY_DATA = new ConcurrentHashMap<>();

    /**
     * A data pack condition, {@code {"condition": "vanilla_plus_features:feature_enabled", "feature": "chalk"}},
     * true while the named switch is on. Data loads at server start and on {@code /reload}.
     */
    public static final ResourceConditionType<FeatureEnabled> FEATURE_ENABLED = ResourceConditionType.create(
            Identifier.fromNamespaceAndPath("vanilla_plus_features", "feature_enabled"), FeatureEnabled.CODEC);

    private FeatureSwitches() {
    }

    public static void initialize() {
        ResourceConditions.register(FEATURE_ENABLED);
    }

    /** Registers a named switch, so data pack conditions can name it and {@code flip} hears when it changes. */
    public static void register(String name, Switch feature, Flip flip) {
        SWITCHES.put(name, feature);
        LISTENERS.add((server, before, after) -> {
            boolean wasOn = feature.isOn(before);
            boolean isOn = feature.isOn(after);
            if (wasOn != isOn) {
                flip.switched(server, isOn);
            }
        });
    }

    /** Hears every change to the settings, for features that cache some of them. */
    public static void onSettingsChanged(Listener listener) {
        LISTENERS.add(listener);
    }

    /**
     * Notes that data loading read a setting, so that changing it reloads the data packs. The
     * {@code feature_enabled} condition, {@link SettingsCondition} and loot table changes call this.
     */
    public static void readByData(String name, Switch setting) {
        READ_BY_DATA.put(name, setting);
    }

    /**
     * Tells the features about new settings, then sends every player their command list again, since commands
     * of a feature that was switched off disappear from it. When a setting that decides which data files load
     * changed, the data packs reload once, as {@code /reload} would, so recipes follow the switch straight away.
     */
    public static void settingsChanged(MinecraftServer server, ServerConfig before, ServerConfig after) {
        for (Listener listener : LISTENERS) {
            listener.settingsChanged(server, before, after);
        }
        boolean dataChanged = READ_BY_DATA.values().stream().anyMatch(setting -> setting.isOn(before) != setting.isOn(after));
        if (dataChanged) {
            // Reloading sends every player their commands again once it finishes.
            server.reloadResources(server.getPackRepository().getSelectedIds()).exceptionally(failure -> {
                LOGGER.warn("Couldn't reload the data packs after a settings change; run /reload", failure);
                return null;
            });
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            server.getCommands().sendCommands(player);
        }
    }

    /**
     * A command requirement: the feature is on and the source has at least {@code level}. Minecraft 26.4 only
     * accepts requirements it can send to clients, which Fabric's permission predicates are.
     */
    public static <T extends PermissionContextOwner> Predicate<T> commandRequirement(BooleanSupplier enabled, PermissionLevel level) {
        return PermissionPredicates.custom(context -> enabled.getAsBoolean() && context.permissionLevel().isEqualOrHigherThan(level),
                false);
    }

    public record FeatureEnabled(String feature) implements ResourceCondition {
        static final MapCodec<FeatureEnabled> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("feature").forGetter(FeatureEnabled::feature)
        ).apply(instance, FeatureEnabled::new));

        @Override
        public ResourceConditionType<?> getType() {
            return FEATURE_ENABLED;
        }

        @Override
        public boolean test(HolderGetter.Provider registries) {
            Switch feature = SWITCHES.get(feature());
            if (feature == null) {
                return false;
            }
            readByData("feature:" + feature(), feature);
            return feature.isOn(ServerConfig.get());
        }
    }
}
