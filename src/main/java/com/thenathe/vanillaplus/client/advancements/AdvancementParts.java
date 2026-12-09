package com.thenathe.vanillaplus.client.advancements;

import com.thenathe.vanillaplus.client.ClientConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.CriterionProgress;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.joml.Vector2i;

/**
 * The list of an advancement's parts shown beside it while hovered: every part, done or missing, in columns.
 * A list too long for the screen is split into pages that turn by themselves.
 */
public final class AdvancementParts {
    private static final Component DONE_MARK = Component.literal("✔").withStyle(ChatFormatting.GREEN);
    private static final Component MISSING_MARK = Component.literal("○").withStyle(ChatFormatting.DARK_GRAY);
    private static final int LINE_HEIGHT = 10;
    private static final int COLUMN_GAP = 10;
    private static final int MARK_GAP = 3;
    private static final int SCREEN_MARGIN = 8;
    private static final int MIN_ROWS = 4;
    private static final int MAX_ROWS = 24;
    private static final long PAGE_MILLIS = 4000;
    /** The frame around an advancement's icon, and the gap between vanilla's hover box and the panel. */
    private static final int ICON_SIZE = 26;
    private static final int PANEL_GAP = 4;

    private AdvancementParts() {
    }

    private record Part(Component name, boolean done) {
    }

    /**
     * Draws the parts list for {@code advancement} beside the hovered icon, on the side away from vanilla's own title
     * and description box (which runs {@code boxWidth} to the right of the icon, or to its left near the screen's
     * right edge). Advancements with a single part already say everything in their description.
     */
    public static void extract(GuiGraphicsExtractor graphics, Font font, AdvancementHolder advancement, AdvancementProgress progress,
                               int iconX, int iconY, int boxWidth) {
        AdvancementRequirements requirements = advancement.value().requirements();
        if (!ClientConfig.get().advancementParts || requirements.size() < 2) {
            return;
        }
        List<Part> parts = new ArrayList<>(requirements.size());
        for (List<String> group : requirements.requirements()) {
            parts.add(part(group, progress));
        }
        int columnWidth = 0;
        for (Part part : parts) {
            columnWidth = Math.max(columnWidth, partWidth(font, part));
        }
        int maxRows = Math.clamp((graphics.guiHeight() - 2 * SCREEN_MARGIN) / LINE_HEIGHT - 2, MIN_ROWS, MAX_ROWS);
        int maxColumns = Math.max(1, (graphics.guiWidth() / 2) / (columnWidth + COLUMN_GAP));
        PartsLayout layout = PartsLayout.of(parts.size(), maxRows, maxColumns);
        int page = layout.pages() > 1 ? (int) (Util.getMillis() / PAGE_MILLIS % layout.pages()) : 0;
        PartsPanel panel = new PartsPanel(parts, layout, page, columnWidth,
                Component.translatable("vanilla_plus_features.advancements.parts", parts.stream().filter(Part::done).count(), parts.size()));
        graphics.tooltip(font, List.of(panel), iconX, iconY, (screenWidth, screenHeight, x, y, width, height) -> {
            int panelY = Math.clamp(y - height / 2, SCREEN_MARGIN, Math.max(SCREEN_MARGIN, screenHeight - height - SCREEN_MARGIN));
            return new Vector2i(panelX(screenWidth, iconX, boxWidth, width), panelY);
        }, null, 0);
    }

    /** Left of the hover box when it fits there, else right of it, else on whichever side has more room. */
    static int panelX(int screenWidth, int iconX, int boxWidth, int panelWidth) {
        boolean boxGoesRight = iconX + boxWidth + ICON_SIZE <= screenWidth;
        int boxLeft = boxGoesRight ? iconX : iconX + ICON_SIZE - boxWidth;
        int boxRight = boxLeft + boxWidth;
        int leftX = boxLeft - PANEL_GAP - panelWidth;
        int rightX = boxRight + PANEL_GAP;
        boolean fitsLeft = leftX >= SCREEN_MARGIN;
        boolean fitsRight = rightX + panelWidth <= screenWidth - SCREEN_MARGIN;
        if (fitsLeft && (boxGoesRight || !fitsRight)) {
            return leftX;
        }
        if (fitsRight) {
            return rightX;
        }
        int roomLeft = boxLeft;
        int roomRight = screenWidth - boxRight;
        return roomLeft >= roomRight ? SCREEN_MARGIN : Math.max(SCREEN_MARGIN, screenWidth - SCREEN_MARGIN - panelWidth);
    }

    /** A requirement met by any one of several parts counts as one part, named after the part that met it. */
    private static Part part(List<String> group, AdvancementProgress progress) {
        for (String criterion : group) {
            CriterionProgress criterionProgress = progress.getCriterion(criterion);
            if (criterionProgress != null && criterionProgress.isDone()) {
                return new Part(CriterionNames.describe(criterion), true);
            }
        }
        return new Part(CriterionNames.describe(group.getFirst()), false);
    }

    private static int partWidth(Font font, Part part) {
        return font.width(DONE_MARK) + MARK_GAP + font.width(part.name());
    }

    private static final class PartsPanel implements ClientTooltipComponent {
        private final List<Part> parts;
        private final PartsLayout layout;
        private final int page;
        private final int columnWidth;
        private final Component header;
        private final Component footer;

        private PartsPanel(List<Part> parts, PartsLayout layout, int page, int columnWidth, Component header) {
            this.parts = parts;
            this.layout = layout;
            this.page = page;
            this.columnWidth = columnWidth;
            this.header = header;
            this.footer = layout.pages() > 1
                    ? Component.translatable("vanilla_plus_features.advancements.page", page + 1, layout.pages())
                    .withStyle(ChatFormatting.GRAY)
                    : null;
        }

        @Override
        public int getHeight(Font font) {
            return (layout.rows() + 1 + (footer != null ? 1 : 0)) * LINE_HEIGHT;
        }

        @Override
        public int getWidth(Font font) {
            int columnsWidth = layout.columns() * columnWidth + (layout.columns() - 1) * COLUMN_GAP;
            int width = Math.max(columnsWidth, font.width(header));
            return footer != null ? Math.max(width, font.width(footer)) : width;
        }

        @Override
        public void extractText(GuiGraphicsExtractor graphics, Font font, int x, int y) {
            graphics.text(font, header, x, y, -1, true);
            int first = page * layout.perPage();
            int last = Math.min(parts.size(), first + layout.perPage());
            for (int index = first; index < last; index++) {
                int slot = index - first;
                int partX = x + slot / layout.rows() * (columnWidth + COLUMN_GAP);
                int partY = y + (slot % layout.rows() + 1) * LINE_HEIGHT;
                Part part = parts.get(index);
                Component mark = part.done() ? DONE_MARK : MISSING_MARK;
                graphics.text(font, mark, partX, partY, -1, true);
                int nameColour = part.done() ? 0xFFFFFFFF : 0xFFA0A0A0;
                graphics.text(font, part.name(), partX + font.width(DONE_MARK) + MARK_GAP, partY, nameColour, true);
            }
            if (footer != null) {
                graphics.text(font, footer, x, y + (layout.rows() + 1) * LINE_HEIGHT, -1, true);
            }
        }
    }
}
