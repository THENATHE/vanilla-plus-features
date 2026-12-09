package com.thenathe.vanillaplus.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.lang.reflect.Field;
import java.util.List;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A data pack load condition that holds while every named server setting is on, for recipes and advancements that
 * belong to a switchable feature:
 *
 * <pre>"fabric:load_conditions": [{"condition": "vanilla_plus_features:settings", "settings": ["hopperModules"]}]</pre>
 *
 * <p>The names are the setting names in {@code vanilla_plus_features-server.json}. Data packs load at start-up and
 * on {@code /reload}; changing a setting a condition read also reloads them (see {@link FeatureSwitches}). An
 * unknown name counts as off, so a misspelt condition hides its file instead of showing it everywhere.
 */
public record SettingsCondition(List<String> settings) implements ResourceCondition {
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    public static final MapCodec<SettingsCondition> CODEC = Codec.STRING.listOf().fieldOf("settings")
            .xmap(SettingsCondition::new, SettingsCondition::settings);
    public static final ResourceConditionType<SettingsCondition> TYPE =
            ResourceConditionType.create(Identifier.fromNamespaceAndPath("vanilla_plus_features", "settings"), CODEC);

    public static void register() {
        ResourceConditions.register(TYPE);
    }

    @Override
    public ResourceConditionType<?> getType() {
        return TYPE;
    }

    @Override
    public boolean test(HolderGetter.Provider registries) {
        ServerConfig config = ServerConfig.get();
        for (String name : settings) {
            FeatureSwitches.readByData("setting:" + name, other -> isOn(other, name));
            if (!isOn(config, name)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isOn(ServerConfig config, String name) {
        try {
            Field field = ServerConfig.class.getField(name);
            if (field.getType() == boolean.class) {
                return field.getBoolean(config);
            }
        } catch (NoSuchFieldException | IllegalAccessException missing) {
            // Reported below.
        }
        LOGGER.warn("A load condition names \"{}\", which is not an on/off server setting; treating it as off", name);
        return false;
    }
}
