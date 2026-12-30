package com.thenathe.vanillaplus.client.settings;

import java.util.function.Supplier;
import net.minecraft.network.chat.Component;

/** A line in a settings page. */
public sealed interface PageRow permits PageRow.Caption, PageRow.Note, Setting, TextListSetting, TextSetting, ActionRow, Preset {
    /** Starts a group. A foldable caption can hide its group; it starts folded unless something in it is changed. */
    record Caption(Component text, boolean foldable) implements PageRow {
    }

    /** A short wrapped paragraph, such as the line that explains presets. It is read again whenever the list is rebuilt. */
    record Note(Supplier<Component> text) implements PageRow {
    }
}
