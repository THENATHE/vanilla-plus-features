package com.thenathe.vanillaplus.protection.command;

import net.minecraft.commands.arguments.IntegerArgument;
import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import com.thenathe.vanillaplus.shop.ShopMessages;
import com.thenathe.vanillaplus.shop.ShopAdmin;
import com.thenathe.vanillaplus.protection.claim.Permissions;

import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import net.minecraft.network.chat.Component;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

/** Player-facing help uses vanilla dialogs or private chat with shared text and styling. */
public final class ShopCommands {
    private static final int PAGES = 5;
    private ShopCommands() { }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(
            Commands.literal("shop")
                .requires(Permissions.commandRequirement(ProtectionAndShops::shopsEnabled, player -> true, true))
                .executes(context -> help(context.getSource(), 1))
                .then(Commands.literal("admin")
                    .requires(Permissions.commandRequirement(Permissions::admin, false))
                    .executes(context -> ShopAdmin.toggle(context.getSource().getPlayerOrException())))
                .then(helpNode("help", true)).then(helpNode("helptext", false))));
    }
    private static LiteralArgumentBuilder<CommandSourceStack> helpNode(String name, boolean dialog) {
        return Commands.literal(name)
            .executes(context -> dialog ? help(context.getSource(), 1) : helpText(context.getSource(), 1))
            .then(Commands.argument("page", IntegerArgument.integer(1, PAGES))
                .executes(context -> dialog ? help(context.getSource(), IntegerArgument.getInteger(context, "page"))
                    : helpText(context.getSource(), IntegerArgument.getInteger(context, "page"))));
    }
    public static int help(CommandSourceStack source, int page) {
        if (source.getPlayer() == null) return helpText(source, page);
        HelpDialogs.shop(source.getPlayer(), page);
        return 1;
    }
    public static int helpText(CommandSourceStack source, int page) {
        for (Component line : content(page)) source.sendSuccess(() -> line, false);
        source.sendSuccess(() -> ShopMessages.helpLine("--------------------------------", false), false);
        source.sendSuccess(() -> ShopMessages.helpLine("Pages: /shop helptext 1 (basics), /shop helptext 2 (sign titles), /shop helptext 3 (owners and locks), /shop helptext 4 (settings), /shop helptext 5 (clusters and kits).", false), false);
        source.sendSuccess(() -> ShopMessages.helpLine("Open the help dialog: /shop help", false), false);
        return 1;
    }
    public static List<Component> content(int page) {
        List<String> lines = lines(page);
        Map<Integer, String> groups = switch (page) {
            case 1 -> Map.of(1, "Create a shop", 4, "Trading and item matching", 7, "Quantities and inventory");
            case 2 -> Map.of(1, "Default controls and overrides", 5, "Trading aliases", 8, "Donations and shared storage");
            case 3 -> Map.of(1, "Ownership and editing", 5, "Shop administration", 7, "Unlimited server shops", 8, "Locks and donations", 12, "Notifications and protection");
            case 4 -> Map.of(1, "Server settings", 4, "Trade receipts", 5, "Diagnostics");
            case 5 -> Map.of(1, "Connect your chests", 4, "Shared trades and permissions", 7, "Shulker storage and kits", 11, "Saved data");
            default -> throw new IllegalArgumentException("Invalid shop help page");
        };
        List<Component> result = new ArrayList<>();
        result.add(ShopMessages.help(lines.getFirst(), true));
        for (int index = 1; index < lines.size(); index++) {
            if (groups.containsKey(index)) {
                result.add(Component.literal(" "));
                result.add(ShopMessages.helpLine(groups.get(index), true));
            }
            result.add(ShopMessages.helpLine(lines.get(index), false));
        }
        return List.copyOf(result);
    }
    private static List<String> lines(int page) {
        return switch (page) {
            case 1 -> List.of(
                "Shop help 1/5 - Create and trade",
                "Attach a sign to a chest, or place it directly above the chest. Fill its four lines:",
                "1: [Shop] | 2: 64 oak_fence | 3: 1 emerald | 4: leave blank for yourself, or enter an owner's name.",
                "Stock an ordinary shop's chest with the top item and bottom currency. The quantities are one complete trade.",
                "Default controls: right-click buys the top item with the bottom item; left-click sells the top item for the bottom item.",
                "Held mode: hold the item you are offering in your MAIN hand and click either button. Holding currency buys; holding goods sells.",
                "Type the beginning of long item names; the setup message confirms the match. Equally good matches need more letters.",
                "Quantities can exceed one stack (up to 65,536 items / 1,024 stacks). Payment can come from your whole main inventory; received overflow drops at your feet.",
                "Missing stock/currency or insufficient shop space cancels the whole trade. Ordinary items exclude customized variants; shulker offers transfer complete boxes with contents."
            );
            case 2 -> List.of(
                "Shop help 2/5 - All first-line variations",
                "[Shop] - Follow the server's configured interaction and buy-only defaults.",
                "[Shop - Held] - Require the offered item in your main hand. The configured buy-only restriction still applies.",
                "[Shop - Click] - Right-click buys; left-click sells. The configured buy-only restriction still applies.",
                "[Shop - 1 Way] - Only buy the TOP item with the BOTTOM item; use the configured interaction method.",
                "[Vendor] - Same one-way behavior as [Shop - 1 Way].",
                "[Store] - Right/left-click trading, explicitly TWO-WAY even if the config is buy-only.",
                "[Barter] - Held-item trading, explicitly TWO-WAY even if the config is buy-only.",
                "[Donate] - Right-click gives your entire main-hand stack to the chest. No payout; no transfer if the whole stack will not fit.",
                "[All] - A separate sign connects face-touching chests into shared storage. See /shop help 5 for clusters and shulkers.",
                "Titles ignore letter case. Owners can edit a title to change behavior without changing ownership; [Shop] restores config defaults."
            );
            case 3 -> List.of(
                "Shop help 3/5 - Owners, server shops and chest locks",
                "On first creation, line 4 may name another known player. A unique prefix of at least 3 letters works; ambiguous names are rejected.",
                "The resolved player owns the shop or lock; the creator gets no extra access. Later edits cannot transfer ownership.",
                "Owner controls: sneak-right-click to edit; sneak-left-click to remove a shop or donation sign. Waxed signs must be replaced to edit.",
                "Only the owner opens or breaks shop chests by default. Operators may edit shop signs, but do not automatically gain chest access.",
                "Operator/admin override: /shop admin toggles opening and breaking all shop, donation and locked chests, plus editing/removing their signs. Sneak-right-click signs to edit; sneak-left-click to remove.",
                "Shop admin starts disabled, is private to you, and resets on logout or server restart. Run /shop admin again to disable. Ownership stays unchanged; it does not grant general claim access.",
                "An operator can put [Server] on line 4 for unlimited buying/selling. Incoming items fill the attached chest; excess is discarded. Without a chest, all incoming items are discarded.",
                "[Lock] or [Locked]: put trusted full names on lines 2 and 3. Line 4 is the owner: blank means you; another known name assigns that owner without adding you.",
                "[Donate] needs a physical chest. Leave line 2 blank to accept any item, or enter an item name such as oak_fence to accept only that type. Shortened names use the same matching as shops; setup confirms the full item name.",
                "Donation line 3 becomes Right-click. Gifts keep custom item data, even when filtered. Multiple lock signs combine their players; shop owners always retain access.",
                "Attached players may open/break chests, edit lock signs to add people, or remove lock signs. Shop offer signs stay owner-controlled. Double chests and hoppers work. Donating grants no access.",
                "Right-click a lock to see all attached players. Lock/edit/break events show names in chat and the console; removal notifies every attached online player. Explosions cannot destroy protected chests, signs or supports.",
                "Valid sign titles turn gold (shops) or aqua (locks); player names turn green, and [Server] turns purple.",
                "A claim owner can use /protect toggle chestlocks to inherit normal container OPENING access for locks/shops. It grants no destruction or sign editing."
            );
            case 4 -> List.of(
                "Shop help 4/5 - Config and diagnostics",
                "In the Vanilla+ Features settings (Protection and shops), shopTradeByHeldItem selects held-item defaults; shopBuyOnly allows only buying the top item with the bottom item. Both default to false.",
                "Current defaults: shopTradeByHeldItem=" + ProtectionAndShops.CONFIG.config().shopTradeByHeldItem
                    + ", shopBuyOnly=" + ProtectionAndShops.CONFIG.config().shopBuyOnly + ". Per-sign titles override them as shown on page 2.",
                "Operators can change these in the settings screen, or edit config/vanilla_plus_features-server.json and use /protect reload. Existing shop ownership and title choices are preserved.",
                "Successful sales/donations send one [Shop] receipt to the customer and a console log. Failed transactions tell only the customer.",
                "debug controls technical console details; debugForOps controls operator chat details. Both default to false.",
                "Temporary operator/admin commands: /protect debug on | /protect debug off | /protect debug reset. The bare /protect debug shows status.",
                "For one channel: /protect debug console on|off|reset or /protect debug ops on|off|reset. These do not change the config file.",
                "Temporary overrides survive /protect reload and clear when the server stops. Reset returns to config. Chat diagnostics still require operator status.",
                "For protection commands, use /protect or /protection."
            );
            case 5 -> List.of(
                "Shop help 5/5 - Chest clusters and shulker kits",
                "Put [All] on a separate chest sign. Leave line 4 blank for yourself, or assign an owner; optional trusted names go on lines 2 and 3.",
                "All face-touching chests share stock and payment space, including vertical connections and paths that turn. Diagonal contact alone does not connect.",
                "Maximum: 256 chest blocks (128 double chests). Empty chests and mixed items count. Each physical chest is counted once.",
                "Place several shop signs anywhere in the cluster: for example, oak_log for diamond and oak_log for iron_ingot. Both use the same stock, with payment stored wherever it fits.",
                "Attached owners and lock lists apply throughout the cluster. You need permission for every chest you connect; shared trading signs keep the same shop owner. Hoppers still work.",
                "Adding/removing chests updates connections. A split side without [All] returns to its individual shop/lock signs. Removing the last [All] ends shared storage. Load the whole cluster before trading.",
                "Shulkers INSIDE regular shop chests supply stock or currency automatically. Payment goes into chest slots; the mod does not pack incoming items into boxes or unpack boxes in your inventory.",
                "To sell a kit, list a shulker item such as blue_shulker_box. The actual stocked box transfers with its contents and name. Selling back accepts that shulker type with its contents intact.",
                "Boxes whose type is named as either trade item are traded whole; their contents are not used for that trade. Other customized loose items remain excluded.",
                "Unlimited [Server] shops copy a matching shulker template from their chest for kit payouts. With no template, they supply empty boxes.",
                "Claims, shops, locks and clusters are saved in the world's data/protection-shop.sqlite. Chest contents remain in Minecraft world files; settings are in config/vanilla_plus_features-server.json."
            );
            default -> throw new IllegalArgumentException("Invalid shop help page");
        };
    }
}
