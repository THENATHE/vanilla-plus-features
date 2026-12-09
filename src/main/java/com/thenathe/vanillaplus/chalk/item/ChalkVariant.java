package com.thenathe.vanillaplus.chalk.item;

import com.thenathe.vanillaplus.chalk.Chalk;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.CommonColors;
import net.minecraft.world.item.DyeColor;

import java.util.Locale;

/** A chalk color, plain or glowing. Items and marks both carry one. */
public record ChalkVariant(DyeColor color, boolean glow) {
    public static final ChalkVariant WHITE = new ChalkVariant(DyeColor.WHITE, false);

    public ChalkVariant withColor(DyeColor newColor) {
        return new ChalkVariant(newColor, glow);
    }

    public ChalkVariant glowing() {
        return new ChalkVariant(color, true);
    }

    /** "red_chalk" or "red_glow_chalk", the same names Chalk used for its items. */
    public String itemPath() {
        return color.getSerializedName() + (glow ? "_glow_chalk" : "_chalk");
    }

    public Identifier itemModel() {
        return Chalk.id(itemPath());
    }

    /**
     * The item's name. The fallback is what players see when the resource pack is missing or has no
     * translation for their language.
     */
    public Component itemName() {
        return Component.translatableWithFallback("item.vanilla_chalk." + itemPath(), englishName());
    }

    public String englishName() {
        String chalk = glow ? "Glow Chalk" : "Chalk";
        return color == DyeColor.WHITE ? chalk : colorName(color) + " " + chalk;
    }

    /** RGB used to tint this variant's item and marks; the same color dyes give a sheep. */
    public int rgb() {
        return CommonColors.TEXTURE_TINT_COLORS.pick(color) & 0xFFFFFF;
    }

    public static String colorName(DyeColor color) {
        StringBuilder name = new StringBuilder();
        for (String word : color.getSerializedName().split("_")) {
            if (!name.isEmpty()) {
                name.append(' ');
            }
            name.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return name.toString();
    }
}
