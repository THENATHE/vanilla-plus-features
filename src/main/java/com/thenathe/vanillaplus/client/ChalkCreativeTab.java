package com.thenathe.vanillaplus.client;

import com.thenathe.vanillaplus.chalk.item.ChalkItems;
import com.thenathe.vanillaplus.chalk.item.ChalkVariant;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Every chalk in the Tools & Utilities creative tab, after the brush, for players with the mod. Players without it
 * use {@code /chalk give}, since a server can't add to the creative menu.
 */
final class ChalkCreativeTab {
    private ChalkCreativeTab() {
    }

    static void register() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
            if (chalkEnabled()) {
                output.insertAfter(Items.BRUSH, creativeChalks());
            }
        });
    }

    /**
     * Whether the world being played has chalk on. A server without the mod shows the entries, as Vanilla Chalk
     * did; chalk taken there is only a banner pattern with a chalk look.
     */
    private static boolean chalkEnabled() {
        if (Minecraft.getInstance().getConnection() == null) {
            return ServerConfig.get().chalk;
        }
        ServerConfig server = ClientState.serverSettings();
        return server == null || server.chalk;
    }

    /** Plain chalk in dye order, then glow chalk in the same order. */
    private static List<ItemStack> creativeChalks() {
        List<ItemStack> chalks = new ArrayList<>();
        for (boolean glow : new boolean[] {false, true}) {
            for (DyeColor color : DyeColor.values()) {
                chalks.add(ChalkItems.create(new ChalkVariant(color, glow)));
            }
        }
        return chalks;
    }
}
