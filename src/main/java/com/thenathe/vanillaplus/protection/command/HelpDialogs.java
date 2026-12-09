package com.thenathe.vanillaplus.protection.command;

import com.thenathe.vanillaplus.protection.claim.Permissions;
import com.thenathe.vanillaplus.protection.claim.FieldService;
import com.thenathe.vanillaplus.shop.ShopMessages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.*;
import net.minecraft.server.dialog.action.StaticAction;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

/** Vanilla dialogs and vanilla custom-click packets; navigation never executes arbitrary commands. */
public final class HelpDialogs {
    private static final List<String> SHOP_TOPICS = List.of("Basics", "Sign titles", "Owners and locks", "Settings", "Clusters and kits");
    private HelpDialogs() { }

    public static void shop(ServerPlayer player, int page) {
        List<ActionButton> buttons = new ArrayList<>();
        for (int index=1; index<=SHOP_TOPICS.size(); index++)
            buttons.add(button(index + ". " + SHOP_TOPICS.get(index-1), "shop/" + index, index == page));
        if (Permissions.useCommands(player)) buttons.add(button("Protection help", "protection", false));
        buttons.add(button("Chat version", "shop/text/" + page, false));
        show(player, ShopMessages.help("Shop help " + page + "/5", true), ShopCommands.content(page), buttons);
    }
    public static void protection(ServerPlayer player) {
        if (!Permissions.useCommands(player)) return;
        show(player, FieldService.prefixed("Protection help"), PreciousStonesCommands.content(player.createCommandSourceStack()), List.of(
            button("Shop help", "shop/1", false), button("Chat version", "protection/text", false)));
    }
    private static ActionButton button(String title, String action, boolean selected) {
        Component label = Component.literal(title).withStyle(selected ? ChatFormatting.GREEN : ChatFormatting.AQUA);
        return new ActionButton(new CommonButtonData(label, 140), Optional.of(new StaticAction(
            new ClickEvent.Custom(Identifier.fromNamespaceAndPath("preciousstones", "help/" + action), Optional.empty()))));
    }
    private static void show(ServerPlayer player, Component title, List<Component> content, List<ActionButton> buttons) {
        List<DialogBody> body = new ArrayList<>();
        for (Component line : content.subList(1, content.size())) body.add(new PlainMessage(line, 300));
        body.add(new PlainMessage(ShopMessages.helpLine("--------------------------------", false), 300));
        CommonDialogData common = new CommonDialogData(title, Optional.empty(), true, false,
            DialogAction.CLOSE, body, List.of());
        ActionButton close = new ActionButton(new CommonButtonData(Component.literal("Close").withStyle(ChatFormatting.AQUA), 140), Optional.empty());
        player.openDialog(Holder.direct(new MultiActionDialog(common, buttons, Optional.of(close), 2)));
    }
    /** Called on the server thread after vanilla has scheduled the packet safely. */
    public static boolean handle(ServerPlayer player, Identifier id) {
        if (!id.getNamespace().equals("preciousstones") || !id.getPath().startsWith("help/")) return false;
        String path = id.getPath().substring("help/".length());
        if (path.equals("protection") || path.equals("protection/text")) {
            if (!Permissions.useCommands(player)) return true;
            if (path.endsWith("/text")) PreciousStonesCommands.helpText(player.createCommandSourceStack());
            else protection(player);
            return true;
        }
        boolean text = path.startsWith("shop/text/");
        String prefix = text ? "shop/text/" : "shop/";
        if (path.startsWith(prefix)) {
            String number = path.substring(prefix.length());
            if (number.matches("[1-5]")) {
                int page = Integer.parseInt(number);
                if (text) ShopCommands.helpText(player.createCommandSourceStack(), page);
                else shop(player, page);
            }
        }
        return true;
    }
}
