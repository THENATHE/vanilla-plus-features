package com.thenathe.vanillaplus.shop;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import java.util.regex.Pattern;

/** Vanilla chat components preserve plain text while clearly separating labels, outcomes and instructions. */
public final class ShopMessages {
    private static final Pattern HIGHLIGHTS = Pattern.compile(
        "\\[(?:Shop(?: - (?:Held|Click|1 Way))?|Vendor|Store|Barter|Donate|All|Lock|Locked|Server)\\]"
            + "|/(?:protection|protect|shop)\\b(?: (?:help(?:text)?(?: [1-5])?|admin|debug(?: (?:console|ops))?(?: (?:on|off|reset))?|toggle(?: (?:[a-z]+|<flag>))(?: (?:on|off))?|info(?: field)?|setname|fields|visualize|allowall|removeall|allowed|allow|remove|enable(?:\\|disable)?|disable|snitch|give|list|reload|on(?:\\|off)?|off|changeowner|delete)(?=\\s|$|[.,;|]))?");
    private ShopMessages() { }

    public static Component info(String text) { return format(text, ChatFormatting.GRAY, true, false); }
    public static Component error(String text) { return format(text, ChatFormatting.RED, false, false); }
    public static Component success(String text) { return format(text, ChatFormatting.GREEN, false, false); }
    public static Component help(String text, boolean heading) {
        return format(text, heading ? ChatFormatting.YELLOW : ChatFormatting.GRAY, !heading, heading);
    }

    public static Component helpLine(String text, boolean heading) {
        return format(text, heading ? ChatFormatting.YELLOW : ChatFormatting.GRAY, !heading, heading, false);
    }
    private static Component format(String text, ChatFormatting bodyColor, boolean highlight, boolean bold) {
        return format(text, bodyColor, highlight, bold, true);
    }
    private static Component format(String text, ChatFormatting bodyColor, boolean highlight, boolean bold, boolean prefix) {
        MutableComponent result = Component.empty();
        if (prefix) result.append(Component.literal("[Shop] ").withStyle(ChatFormatting.GOLD));
        if (!highlight) {
            MutableComponent body = Component.literal(text).withStyle(bodyColor);
            if (bold) body.withStyle(ChatFormatting.BOLD);
            return result.append(body);
        }
        var matches = HIGHLIGHTS.matcher(text);
        int offset = 0;
        while (matches.find()) {
            if (matches.start() > offset) result.append(Component.literal(text.substring(offset, matches.start())).withStyle(bodyColor));
            result.append(Component.literal(matches.group()).withStyle(matches.group().startsWith("/") ? ChatFormatting.AQUA : ChatFormatting.YELLOW));
            offset = matches.end();
        }
        if (offset < text.length()) result.append(Component.literal(text.substring(offset)).withStyle(bodyColor));
        return result;
    }
}
