package com.thenathe.vanillaplus.client.bars;

import com.thenathe.vanillaplus.client.ClientConfig;
import com.thenathe.vanillaplus.client.mixin.HudAccessor;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.StatusBarHeightProvider;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * Compact health and armour bars: past twenty points, hearts and armour fold into layers over one row of ten icons
 * instead of adding rows, with a "×2" counter beside the row. Also a toughness bar above the food bar.
 *
 * <p>The health bar tells Fabric's status bar registry its compact height, so the armour bar and anything stacked
 * on the left move down with it. Vanilla's own layout is kept whenever nothing needs layers.
 */
public final class CompactBars {
    public static final Identifier TOUGHNESS_BAR = Identifier.fromNamespaceAndPath("vanilla_plus_features", "toughness_bar");

    static final Identifier LAYER_HEART_FULL = sprite("hud/layer_heart_full");
    static final Identifier LAYER_HEART_HALF = sprite("hud/layer_heart_half");
    private static final Identifier TOUGHNESS_FULL = sprite("hud/toughness_full");
    private static final Identifier TOUGHNESS_HALF = sprite("hud/toughness_half");
    private static final Identifier TOUGHNESS_EMPTY = sprite("hud/toughness_empty");
    private static final Identifier ARMOR_FULL = Identifier.withDefaultNamespace("hud/armor_full");
    private static final Identifier ARMOR_HALF = Identifier.withDefaultNamespace("hud/armor_half");
    private static final Identifier ARMOR_EMPTY = Identifier.withDefaultNamespace("hud/armor_empty");

    static final int ICONS_PER_ROW = 10;
    static final int ICON_SIZE = 9;
    static final int ICON_SPACING = 8;
    static final int ROW_HEIGHT = 10;
    private static final int REGENERATION_LIFT = 2;
    private static final int LOW_HEALTH = 4;
    private static final int COUNTER_GAP = 2;
    private static final int COUNTER_COLOUR = 0xFFFFFFFF;
    /** Vanilla seeds its low-health jiggle the same way, so the hearts shake as they always did. */
    private static final long JIGGLE_SEED = 312871L;
    private static final RandomSource JIGGLE = RandomSource.create();

    private CompactBars() {
    }

    public static void register() {
        HudStatusBarHeightRegistry.replaceLeft(VanillaHudElements.HEALTH_BAR, vanilla -> player -> healthBarHeight(player, vanilla));
        HudStatusBarHeightRegistry.addRight(TOUGHNESS_BAR, player -> toughnessShown(player) ? ROW_HEIGHT : 0);
        HudElementRegistry.attachElementAfter(VanillaHudElements.AIR_BAR, TOUGHNESS_BAR, CompactBars::extractToughness);
    }

    // Health

    private static int healthBarHeight(Player player, StatusBarHeightProvider vanilla) {
        int displayHealth = ((HudAccessor) Minecraft.getInstance().gui.hud).vanillaPlus$displayHealth();
        float maxHealth = Math.max((float) player.getAttributeValue(Attributes.MAX_HEALTH),
                Math.max(displayHealth, Mth.ceil(player.getHealth())));
        int absorption = Mth.ceil(player.getAbsorptionAmount());
        if (!compactHealth(maxHealth, absorption)) {
            return vanilla.getStatusBarHeight(player);
        }
        return absorption > 0 ? 2 * ROW_HEIGHT : ROW_HEIGHT;
    }

    private static boolean compactHealth(float maxHealth, int absorption) {
        ClientConfig config = ClientConfig.get();
        return config.compactBars && config.compactHealth
                && (Layers.needsLayers(Mth.ceil(maxHealth)) || Layers.needsLayers(absorption));
    }

    /**
     * Draws the hearts in place of vanilla when they need layers: the health row on the base line and, if there is
     * any, absorption in its own row above. Returns false to leave the hearts to vanilla.
     */
    public static boolean extractHearts(GuiGraphicsExtractor graphics, Player player, int xLeft, int yLineBase,
                                        int regenerationIndex, float maxHealth, int currentHealth, int absorption,
                                        boolean blink, int tickCount) {
        if (!compactHealth(maxHealth, absorption)) {
            return false;
        }
        HeartSprites.Kind kind = HeartSprites.kindFor(player);
        boolean hardcore = player.level().getLevelData().isHardcore();
        boolean jiggle = currentHealth + absorption <= LOW_HEALTH;
        JIGGLE.setSeed(tickCount * JIGGLE_SEED);
        int healthHearts = Math.min(ICONS_PER_ROW, Mth.ceil(maxHealth / 2.0F));
        int liftedColumn = regenerationIndex >= 0 && regenerationIndex < Mth.ceil(maxHealth / 2.0F)
                ? regenerationIndex % ICONS_PER_ROW : -1;
        int[] rowOffsets = new int[ICONS_PER_ROW];
        for (int column = 0; column < ICONS_PER_ROW; column++) {
            rowOffsets[column] = (jiggle ? JIGGLE.nextInt(2) : 0) - (column == liftedColumn ? REGENERATION_LIFT : 0);
        }

        HeartRow health = new HeartRow(xLeft, yLineBase, healthHearts, rowOffsets, hardcore, blink);
        health.extract(graphics, currentHealth, kind);
        if (absorption > 0) {
            int absorbingHearts = Math.min(ICONS_PER_ROW, Mth.ceil(absorption / 2.0F));
            HeartRow absorbing = new HeartRow(xLeft, yLineBase - ROW_HEIGHT, absorbingHearts, new int[ICONS_PER_ROW], hardcore, false);
            absorbing.extract(graphics, absorption, kind == HeartSprites.Kind.WITHERED ? kind : HeartSprites.Kind.ABSORBING);
        }
        return true;
    }

    /** One row of hearts on the left, starting at {@code x}, each heart nudged by its offset. */
    private record HeartRow(int x, int y, int hearts, int[] offsets, boolean hardcore, boolean blink) {
        void extract(GuiGraphicsExtractor graphics, int points, HeartSprites.Kind kind) {
            for (int column = 0; column < hearts; column++) {
                graphics.blitSprite(GuiPipeline.TEXTURED, HeartSprites.container(hardcore, blink), iconX(column), iconY(column),
                        ICON_SIZE, ICON_SIZE);
            }
            Layers layers = Layers.of(points);
            if (layers.hasLayerBelow()) {
                extractLayer(graphics, layers.layer() - 1, Layers.POINTS_PER_LAYER, kind, false);
            }
            extractLayer(graphics, layers.layer(), layers.onTop(), kind, true);
            extractCounter(graphics, layers, x, y, false);
        }

        private void extractLayer(GuiGraphicsExtractor graphics, int layer, int points, HeartSprites.Kind kind, boolean top) {
            int colour = ClientConfig.get().layerColour;
            for (int column = 0; column < hearts && column * 2 < points; column++) {
                boolean half = column * 2 + 1 == points;
                int x = iconX(column);
                int y = iconY(column);
                if (kind.showsEffect()) {
                    // Poison, wither and freezing keep their own hearts on every layer; lower ones are only darker.
                    int tint = top ? ARGB.white(1.0F) : LayerColours.below(0xFFFFFF);
                    graphics.blitSprite(GuiPipeline.TEXTURED, HeartSprites.heart(kind, hardcore, half), x, y, ICON_SIZE, ICON_SIZE, tint);
                } else if (layer == 0) {
                    graphics.blitSprite(GuiPipeline.TEXTURED, HeartSprites.heart(kind, hardcore, half), x, y, ICON_SIZE, ICON_SIZE);
                } else {
                    int tint = top ? LayerColours.top(colour) : LayerColours.below(colour);
                    graphics.blitSprite(GuiPipeline.TEXTURED, half ? LAYER_HEART_HALF : LAYER_HEART_FULL, x, y, ICON_SIZE, ICON_SIZE, tint);
                }
            }
        }

        private int iconX(int column) {
            return x + column * ICON_SPACING;
        }

        private int iconY(int column) {
            return y + offsets[column];
        }
    }

    // Armour

    /** Draws the armour row in place of vanilla when it needs layers. Returns false to leave it to vanilla. */
    public static boolean extractArmor(GuiGraphicsExtractor graphics, Player player, int y, int xLeft) {
        ClientConfig config = ClientConfig.get();
        int armor = player.getArmorValue();
        if (!config.compactBars || !config.compactArmour || !Layers.needsLayers(armor)) {
            return false;
        }
        Layers layers = Layers.of(armor);
        extractPointRow(graphics, xLeft, y, layers, false,
                new PointSprites(ARMOR_FULL, ARMOR_HALF, ARMOR_EMPTY), true);
        return true;
    }

    // Toughness

    private static int toughness(Player player) {
        return Mth.floor(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
    }

    private static boolean toughnessShown(Player player) {
        ClientConfig config = ClientConfig.get();
        return config.compactBars && config.toughnessBar && toughness(player) > 0;
    }

    private static void extractToughness(GuiGraphicsExtractor graphics) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !toughnessShown(player)) {
            return;
        }
        int y = graphics.guiHeight() - HudStatusBarHeightRegistry.getHeight(TOUGHNESS_BAR);
        int xRight = graphics.guiWidth() / 2 + 91;
        int toughness = toughness(player);
        boolean layered = ClientConfig.get().compactArmour && Layers.needsLayers(toughness);
        Layers layers = layered ? Layers.of(toughness) : new Layers(0, Math.min(toughness, Layers.POINTS_PER_LAYER));
        extractPointRow(graphics, xRight, y, layers, true,
                new PointSprites(TOUGHNESS_FULL, TOUGHNESS_HALF, TOUGHNESS_EMPTY), layered);
    }

    // Shared

    private record PointSprites(Identifier full, Identifier half, Identifier empty) {
    }

    /**
     * A row of ten icons worth two points each, as armour is drawn. Lower layers are tinted, the first one is drawn
     * in the icon's own colours. Right-aligned rows fill from the right, as the food bar does.
     */
    private static void extractPointRow(GuiGraphicsExtractor graphics, int edgeX, int y, Layers layers, boolean fromRight,
                                        PointSprites sprites, boolean showCounter) {
        int colour = ClientConfig.get().layerColour;
        for (int icon = 0; icon < ICONS_PER_ROW; icon++) {
            int x = fromRight ? edgeX - icon * ICON_SPACING - ICON_SIZE : edgeX + icon * ICON_SPACING;
            int point = icon * 2 + 1;
            if (layers.hasLayerBelow()) {
                int below = layers.layer() == 1 ? ARGB.white(1.0F) : LayerColours.below(colour);
                graphics.blitSprite(GuiPipeline.TEXTURED, sprites.full(), x, y, ICON_SIZE, ICON_SIZE, below);
            } else if (point > layers.onTop()) {
                graphics.blitSprite(GuiPipeline.TEXTURED, sprites.empty(), x, y, ICON_SIZE, ICON_SIZE);
            }
            int top = layers.layer() == 0 ? ARGB.white(1.0F) : LayerColours.top(colour);
            if (point < layers.onTop()) {
                graphics.blitSprite(GuiPipeline.TEXTURED, sprites.full(), x, y, ICON_SIZE, ICON_SIZE, top);
            } else if (point == layers.onTop()) {
                graphics.blitSprite(GuiPipeline.TEXTURED, sprites.half(), x, y, ICON_SIZE, ICON_SIZE, top);
            }
        }
        if (showCounter) {
            extractCounter(graphics, layers, edgeX, y, fromRight);
        }
    }

    /** "×2" beside a row on its second layer: left of a left-hand row, right of a right-hand one. */
    static void extractCounter(GuiGraphicsExtractor graphics, Layers layers, int rowEdgeX, int y, boolean rightSide) {
        if (!ClientConfig.get().layerCounters || !layers.hasLayerBelow()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        String text = "×" + (layers.layer() + 1);
        int x = rightSide ? rowEdgeX + COUNTER_GAP : rowEdgeX - minecraft.font.width(text) - COUNTER_GAP;
        graphics.text(minecraft.font, text, x, y + 1, COUNTER_COLOUR, true);
    }

    private static Identifier sprite(String path) {
        return Identifier.fromNamespaceAndPath("vanilla_plus_features", path);
    }
}
