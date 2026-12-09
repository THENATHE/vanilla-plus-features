package com.thenathe.vanillaplus.chalk.legacy;

import com.thenathe.vanillaplus.chalk.item.ChalkVariant;
import net.minecraft.world.item.DyeColor;

/**
 * The names original Chalk (3.2.0, with or without the Colorful Addon, standalone or inside Vanilla++)
 * used for its items and mark blocks: {@code chalk:red_chalk}, {@code chalk:red_glow_chalk},
 * {@code chalk:red_chalk_mark} and {@code chalk:red_glow_chalk_mark}, for all sixteen dye colors.
 */
final class LegacyChalk {
    static final String NAMESPACE = "chalk:";

    private LegacyChalk() {
    }

    /** The variant of an original Chalk item ID, or null for anything else. */
    static ChalkVariant itemVariant(String id) {
        return parse(id, "");
    }

    /** The variant of an original Chalk mark block ID, or null for anything else. */
    static ChalkVariant markVariant(String id) {
        return parse(id, "_mark");
    }

    private static ChalkVariant parse(String id, String suffix) {
        if (id == null || !id.startsWith(NAMESPACE) || !id.endsWith("_chalk" + suffix)) {
            return null;
        }
        String name = id.substring(NAMESPACE.length(), id.length() - "_chalk".length() - suffix.length());
        boolean glow = name.endsWith("_glow");
        if (glow) {
            name = name.substring(0, name.length() - "_glow".length());
        }
        DyeColor color = DyeColor.byName(name, null);
        return color == null ? null : new ChalkVariant(color, glow);
    }
}
