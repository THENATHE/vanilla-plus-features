package com.thenathe.vanillaplus.shop;

import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import java.util.LinkedHashSet;
import java.util.Set;

/** Apply vanilla component colors to registered signs, including signs saved by older releases. */
public final class ShopSignColors {
    private static final Set<SignBlockEntity> PENDING = new LinkedHashSet<>();
    private ShopSignColors() { }
    public static void register() {
        // Block-entity data may still be loading during this callback; color it at the end of the tick.
        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof SignBlockEntity sign) PENDING.add(sign);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Set<SignBlockEntity> signs = new LinkedHashSet<>(PENDING);
            PENDING.clear();
            for (SignBlockEntity sign : signs) refresh(sign);
        });
    }
    public static void loaded(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) for (ShopRecord record : ShopService.STORE.all()) {
            if (record.dimension.equals(com.thenathe.vanillaplus.protection.claim.FieldService.dimension(level))
                && level.hasChunkAt(record.signPos()) && level.getBlockEntity(record.signPos()) instanceof SignBlockEntity sign)
                refresh(sign);
        }
    }
    public static void clear() { PENDING.clear(); }
    public static void refresh(SignBlockEntity sign) {
        if (!ProtectionAndShops.shopsEnabled() || !(sign.getLevel() instanceof ServerLevel level) || sign.isRemoved()
            || !level.hasChunkAt(sign.getBlockPos()) || level.getBlockEntity(sign.getBlockPos()) != sign) return;
        ShopRecord record = ShopService.at(level, sign.getBlockPos());
        if (record == null) return;
        SignText text = record.front ? sign.getText(net.minecraft.world.level.block.entity.SignTextSlot.FRONT) : sign.getText(net.minecraft.world.level.block.entity.SignTextSlot.BACK);
        SignText.Mutable updated = text.asMutable();
        boolean changed = false;
        for (int line = 0; line < 4; line++) {
            if (line != 0 && line != 3 && !record.locked) continue;
            ChatFormatting color = line == 0 ? (record.locked ? ChatFormatting.AQUA : ChatFormatting.GOLD)
                : line == 3 && record.serverShop ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GREEN;
            Component plain = text.getMessages(false).get(line), filtered = text.getMessages(true).get(line);
            TextColor expected = TextColor.fromLegacyFormat(color);
            if (expected.equals(plain.getStyle().getColor()) && expected.equals(filtered.getStyle().getColor())) continue;
            updated.setLine(line, plain.copy().withStyle(color), filtered.copy().withStyle(color));
            changed = true;
        }
        if (changed) {
            sign.setText(updated.asImmutable(), record.front ? net.minecraft.world.level.block.entity.SignTextSlot.FRONT : net.minecraft.world.level.block.entity.SignTextSlot.BACK);
            sign.setChanged();
            level.sendBlockUpdated(sign.getBlockPos(), sign.getBlockState(), sign.getBlockState(), 3);
        }
    }
}
