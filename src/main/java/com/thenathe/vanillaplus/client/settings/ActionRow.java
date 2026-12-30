package com.thenathe.vanillaplus.client.settings;

import net.minecraft.network.chat.Component;

/** A button as wide as the list that does something at once instead of holding a value. */
public record ActionRow(String key, Runnable action) implements PageRow, Described {
    @Override
    public Component label() {
        return Component.translatable("vanilla_plus_features.action." + key);
    }

    @Override
    public Component description() {
        return Component.translatable("vanilla_plus_features.action." + key + ".description");
    }

    @Override
    public Component valueText() {
        return null;
    }

    @Override
    public boolean changed() {
        return false;
    }

    @Override
    public void reset() {
    }
}
