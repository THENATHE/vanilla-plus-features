package com.thenathe.vanillaplus.client.villagerinventory;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/**
 * A villager's inventory for players with the mod: a status panel with its breeding food and trading experience,
 * the villager itself to the right, and its eight slots in a row underneath. The ninth slot of the server's menu
 * holds the status as an item; here it is read into the panel instead of shown as a slot.
 */
public final class VillagerInventoryScreen extends AbstractContainerScreen<ChestMenu> {
    private static final Identifier CHEST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final Identifier SLOT_SPRITE = Identifier.withDefaultNamespace("container/slot");

    private static final int IMAGE_WIDTH = 176;
    private static final int IMAGE_HEIGHT = 190;
    /** The chest texture's title strip, and a plain band below it that is stretched to fill the upper half. */
    private static final int HEADER_HEIGHT = 17;
    private static final int PLAIN_BAND_V = 6;
    private static final int PLAIN_BAND_HEIGHT = 4;
    /** Where the chest texture's player inventory part starts on the screen and in the texture. */
    private static final int INVENTORY_PART_Y = 94;
    private static final int INVENTORY_PART_V = 126;
    private static final int INVENTORY_PART_HEIGHT = 96;

    private static final int PANEL_TOP = 17;
    private static final int PANEL_BOTTOM = 71;
    private static final int STATUS_LEFT = 7;
    private static final int STATUS_RIGHT = 114;
    private static final int PORTRAIT_LEFT = 117;
    private static final int PORTRAIT_RIGHT = 169;
    private static final float PORTRAIT_SCALE = 24.0F;
    private static final int TEXT_PADDING = 4;
    private static final int LINE_HEIGHT = 9;

    /** How far this layout moves the chest menu's slots down: its villager row, then the player's inventory. */
    private static final int VILLAGER_ROW_SHIFT = 58;
    private static final int INVENTORY_SHIFT = 59;
    private static final int VILLAGER_SLOTS = 8;
    private static final int INFO_SLOT = 8;
    private static final int CHEST_SLOTS = 9;

    private static final int PANEL_FILL = 0xFF2E2A26;
    private static final int PANEL_EDGE = 0xFF555555;
    private static final int PORTRAIT_FILL = 0xFF1B1D22;
    private static final int READY_COLOR = 0xFF9BE15D;
    private static final int WAITING_COLOR = 0xFFF2A65A;
    private static final int NEUTRAL_COLOR = 0xFFD8D8D8;
    private static final int DETAIL_COLOR = 0xFFB4B4B4;
    private static final TextColor NOTE_COLOR = TextColor.fromLegacyFormat(ChatFormatting.DARK_GRAY);

    private final AbstractVillager villager;

    public VillagerInventoryScreen(ChestMenu menu, Inventory inventory, Component title, AbstractVillager villager) {
        super(menu, inventory, title, IMAGE_WIDTH, IMAGE_HEIGHT);
        this.villager = villager;
    }

    @Override
    protected void updateSlotWidgets() {
        List<SlotWidget> widgets = new ArrayList<>();
        for (Slot slot : menu.slots) {
            if (slot.index == INFO_SLOT) {
                continue;
            }
            int shift = slot.index < CHEST_SLOTS ? VILLAGER_ROW_SHIFT : INVENTORY_SHIFT;
            widgets.add(new SlotWidget(slot, minecraft, imageWidth, leftPos, topPos + shift, SlotWidget.defaultTooltip(minecraft)));
        }
        setSlotWidgets(widgets);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int left = leftPos;
        int top = topPos;
        graphics.blit(GuiPipeline.TEXTURED, CHEST_BACKGROUND, left, top, 0.0F, 0.0F, imageWidth, HEADER_HEIGHT, 256, 256);
        graphics.blit(GuiPipeline.TEXTURED, CHEST_BACKGROUND, left, top + HEADER_HEIGHT, 0.0F, PLAIN_BAND_V, imageWidth,
                INVENTORY_PART_Y - HEADER_HEIGHT, imageWidth, PLAIN_BAND_HEIGHT, 256, 256);
        graphics.blit(GuiPipeline.TEXTURED, CHEST_BACKGROUND, left, top + INVENTORY_PART_Y, 0.0F, INVENTORY_PART_V, imageWidth,
                INVENTORY_PART_HEIGHT, 256, 256);

        for (int index = 0; index < VILLAGER_SLOTS; index++) {
            Slot slot = menu.getSlot(index);
            graphics.blitSprite(GuiPipeline.TEXTURED, SLOT_SPRITE, left + slot.x - 1, top + slot.y + VILLAGER_ROW_SHIFT - 1, 18, 18);
        }

        insetPanel(graphics, left + STATUS_LEFT, top + PANEL_TOP, left + STATUS_RIGHT, top + PANEL_BOTTOM, PANEL_FILL);
        insetPanel(graphics, left + PORTRAIT_LEFT, top + PANEL_TOP, left + PORTRAIT_RIGHT, top + PANEL_BOTTOM, PORTRAIT_FILL);
        if (villager.isAlive()) {
            EntityPortraitWidget.extractEntityInInventoryFollowsMouse(graphics, left + PORTRAIT_LEFT + 1, top + PANEL_TOP + 1,
                    left + PORTRAIT_RIGHT - 1, top + PANEL_BOTTOM - 1, PORTRAIT_SCALE, 0.0625F, villager);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        super.extractLabels(graphics);
        ItemStack status = menu.getSlot(INFO_SLOT).getItem();
        if (status.isEmpty()) {
            return;
        }
        int x = STATUS_LEFT + TEXT_PADDING;
        int y = PANEL_TOP + TEXT_PADDING;
        int width = STATUS_RIGHT - STATUS_LEFT - 2 * TEXT_PADDING;
        int bottom = PANEL_BOTTOM - TEXT_PADDING;

        // The server styles these lines for a tooltip; they are redrawn in colours that read on the dark panel.
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(Component.literal(status.getHoverName().getString()), width));
        int headlineLines = lines.size();
        ItemLore lore = status.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
        for (Component line : lore.lines()) {
            // Dark grey lines explain the figures in the tooltip; the panel has room only for the figures.
            if (NOTE_COLOR.equals(line.getStyle().getColor())) {
                continue;
            }
            lines.addAll(font.split(Component.literal(line.getString()), width));
        }
        for (int index = 0; index < lines.size() && y + font.lineHeight <= bottom; index++) {
            int color = index < headlineLines ? headlineColor(status) : DETAIL_COLOR;
            graphics.text(font, lines.get(index), x, y, color, false);
            y += index == headlineLines - 1 ? LINE_HEIGHT + 1 : LINE_HEIGHT;
        }
    }

    private static int headlineColor(ItemStack status) {
        if (status.is(Items.STAINED_GLASS_PANE.pick(DyeColor.LIME))) {
            return READY_COLOR;
        }
        if (status.is(Items.STAINED_GLASS_PANE.pick(DyeColor.ORANGE))) {
            return WAITING_COLOR;
        }
        return NEUTRAL_COLOR;
    }

    private static void insetPanel(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int fill) {
        graphics.fill(x0, y0, x1, y1, PANEL_EDGE);
        graphics.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill);
    }
}
