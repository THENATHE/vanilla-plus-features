package com.thenathe.vanillaplus.client.settings;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;

/** A row holding a line of text, such as a message players see, with its field under the label. */
public final class TextSetting implements PageRow, Described {
    private final String key;
    private final String defaultValue;
    private final int maxLength;
    private final Supplier<String> getter;
    private final Consumer<String> setter;

    public TextSetting(String key, String defaultValue, int maxLength, Supplier<String> getter, Consumer<String> setter) {
        this.key = key;
        this.defaultValue = defaultValue;
        this.maxLength = maxLength;
        this.getter = getter;
        this.setter = setter;
    }

    public String value() {
        return getter.get();
    }

    public void set(String value) {
        setter.accept(value);
    }

    public int maxLength() {
        return maxLength;
    }

    /** Shown in an empty field, since leaving it empty brings the default back. */
    public Component placeholder() {
        return Component.literal(defaultValue);
    }

    @Override
    public Component label() {
        return Component.translatable("vanilla_plus_features.setting." + key);
    }

    @Override
    public Component description() {
        return Component.translatable("vanilla_plus_features.setting." + key + ".description");
    }

    @Override
    public Component valueText() {
        return null;
    }

    @Override
    public boolean changed() {
        return !value().equals(defaultValue);
    }

    @Override
    public void reset() {
        setter.accept(defaultValue);
    }
}
